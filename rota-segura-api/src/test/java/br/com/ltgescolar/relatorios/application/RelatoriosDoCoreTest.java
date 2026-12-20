package br.com.ltgescolar.relatorios.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.ltgescolar.alunos.application.AlunoResumo;
import br.com.ltgescolar.alunos.application.CatalogoAlunosService;
import br.com.ltgescolar.alunos.application.FiltroAlunos;
import br.com.ltgescolar.auth.application.AuditoriaService;
import br.com.ltgescolar.auth.application.EscopoService;
import br.com.ltgescolar.auth.domain.Escopo;
import br.com.ltgescolar.auth.domain.Perfil;
import br.com.ltgescolar.jornada.application.JornadaService;
import br.com.ltgescolar.jornada.application.VisaoDoDiaService;
import br.com.ltgescolar.presenca.application.CalendarioLetivo;
import br.com.ltgescolar.presenca.integration.IndicadoresDoCore;
import br.com.ltgescolar.relatorios.application.RelatoriosService.Pedido;
import br.com.ltgescolar.relatorios.domain.Tabela;
import br.com.ltgescolar.relatorios.domain.TipoRelatorio;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import br.com.ltgescolar.shared.integration.core.dominio.DominiosDoCore;
import br.com.ltgescolar.shared.integration.core.dominio.PendenciasDeDominioCore;
import br.com.ltgescolar.shared.integration.core.recurso.PresencaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.RefCoreDto;
import br.com.ltgescolar.shared.integration.fonte.Fonte;
import br.com.ltgescolar.shared.integration.fonte.FontesDeDadosProperties;
import br.com.ltgescolar.veiculos.integration.FonteDeVeiculos;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Relatório de frequência por aluno com a presença no CORE: soma das linhas diárias. Dados fictícios. */
class RelatoriosDoCoreTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 15);
    private static final LocalDate INICIO = HOJE.minusDays(6);

    private final IndicadoresDoCore indicadores = mock(IndicadoresDoCore.class);
    private final EscopoService escopo = mock(EscopoService.class);
    private final VisaoDoDiaService visao = mock(VisaoDoDiaService.class);
    private final PendenciasDeDominioCore pendencias = new PendenciasDeDominioCore(Clock.systemUTC());
    private RelatoriosService service;

    @BeforeEach
    void montar() {
        JornadaService jornadas = mock(JornadaService.class);
        when(jornadas.hoje()).thenReturn(HOJE);
        CatalogoAlunosService catalogo = mock(CatalogoAlunosService.class);
        when(catalogo.doAno(any(), eq(2026))).thenReturn(List.of(aluno(1, "Bruna Fictícia", "Pré I", 3L),
                aluno(2, "Ana Fictícia", "5º ano", 3L), aluno(9, "Caio Fictício", "5º ano", 4L)));
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.ADMIN, Set.of(), Set.of()));
        service = new RelatoriosService(jornadas, visao, mock(CalendarioLetivo.class), mock(FonteDeVeiculos.class),
                escopo, mock(AuditoriaService.class),
                new FontesDeDadosProperties(Fonte.CORE, Fonte.CORE, Fonte.CORE, Fonte.CORE, false), indicadores,
                new DominiosDoCore(pendencias), catalogo, 75);
    }

    @Test
    void somaAsLinhasDiariasPorAlunoComARegraDoCore() {
        linhas(null, null, false,
                p(1, 3, "presente"), p(1, 3, "atraso"), p(1, 3, "saida_antecipada"), p(1, 3, "ausente"),
                p(2, 3, "presente"), p(2, 3, "presente"));

        Tabela t = service.gerar(new Pedido(TipoRelatorio.FREQUENCIA, null, null, FiltroAlunos.NENHUM));

        assertThat(t.colunas()).containsExactly("ID", "Aluno", "Turma", "Ano escolar", "Escola", "Dias letivos",
                "Presenças", "Faltas", "Atrasos", "Frequência (%)");
        assertThat(t.linhas()).as("ordem por nome").extracting(l -> l.get(0)).containsExactly("2", "1");
        assertThat(t.linhas().get(1)).containsExactly("1", "Bruna Fictícia", "Turma 30", "Pré I", "Escola Fictícia 3",
                "4", "3", "1", "1", "75.0");
        assertThat(t.linhas().get(0)).endsWith("2", "2", "0", "0", "100.0");
        assertThat(t.titulo()).contains("calculada pelo painel").doesNotContain("incompleto");
        assertThat(t.periodo()).isEqualTo("09/12/2026 a 15/12/2026");
        verify(visao, never()).montar(any(), any(), any(), any());
    }

    @Test
    void soAbaixoDoMinimoDeixaDeForaQuemChegouAoLimite() {
        linhas(null, null, false,
                p(1, 3, "presente"), p(1, 3, "presente"), p(1, 3, "presente"), p(1, 3, "ausente"),
                p(2, 3, "presente"), p(2, 3, "ausente"));

        Tabela t = service.gerar(new Pedido(TipoRelatorio.FREQUENCIA, null, null, FiltroAlunos.NENHUM, true));

        assertThat(t.linhas()).as("75% exatos não ficam abaixo de 75%").extracting(l -> l.get(0)).containsExactly("2");
        assertThat(t.titulo()).contains("abaixo de 75%");
        assertThat(service.previa(new Pedido(TipoRelatorio.FREQUENCIA, null, null, FiltroAlunos.NENHUM, true))
                .frequenciaMinima()).isEqualTo(75);
    }

    @Test
    void quemERestritoPedeSoAsEscolasDeleEDescartaOResto() {
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.DIRETOR, Set.of(3L), Set.of()));
        linhas(3L, null, false, p(1, 3, "presente"), p(9, 4, "presente"));

        Tabela t = service.gerar(new Pedido(TipoRelatorio.FREQUENCIA, null, null, FiltroAlunos.NENHUM));

        assertThat(t.linhas()).extracting(l -> l.get(0)).containsExactly("1");
        verify(indicadores, never()).doPeriodo(any(), any(), eq(null), any());
    }

    @Test
    void filtrosDeAnoEscolarETurnoUsamOCadastroEPassamTurmaAoCore() {
        linhas(null, 30L, false, p(1, 3, "presente"), p(2, 3, "ausente"), p(77, 3, "presente"));

        Tabela t = service.gerar(new Pedido(TipoRelatorio.FREQUENCIA, null, null,
                new FiltroAlunos(null, null, "5º ano", 30L, null)));

        assertThat(t.linhas()).as("aluno fora do cadastro não passa no filtro de ano escolar")
                .extracting(l -> l.get(0)).containsExactly("2");
    }

    @Test
    void alunoForaDoCadastroEntraComONomeDoCoreQuandoNaoHaFiltroDeCadastro() {
        linhas(null, null, false, p(77, 3, "presente"));

        Tabela t = service.gerar(new Pedido(TipoRelatorio.FREQUENCIA, null, null, FiltroAlunos.NENHUM));

        assertThat(t.linhas()).singleElement().satisfies(l -> {
            assertThat(l.get(1)).isEqualTo("Fictício 77");
            assertThat(l.get(2)).isEmpty();
        });
    }

    @Test
    void situacaoDesconhecidaEIgnoradaEViraPendencia() {
        linhas(null, null, false, p(1, 3, "presente"), p(1, 3, "valor_novo"));

        Tabela t = service.gerar(new Pedido(TipoRelatorio.FREQUENCIA, null, null, FiltroAlunos.NENHUM));

        assertThat(t.linhas()).singleElement().satisfies(l -> assertThat(l.get(5)).isEqualTo("1"));
        assertThat(pendencias.vistasNosUltimos(Duration.ofMinutes(1)))
                .extracting(PendenciasDeDominioCore.Pendencia::valor).containsExactly("valor_novo");
    }

    @Test
    void avisaQuandoOCoreTemMaisLinhasQueOLimiteLido() {
        linhas(null, null, true, p(1, 3, "presente"));

        assertThat(service.gerar(new Pedido(TipoRelatorio.FREQUENCIA, null, null, FiltroAlunos.NENHUM)).titulo())
                .contains("incompleto");
    }

    @Test
    void periodoNoFuturoNaoConsultaOCore() {
        Tabela t = service.gerar(new Pedido(TipoRelatorio.FREQUENCIA, HOJE.plusDays(1), HOJE.plusDays(2),
                FiltroAlunos.NENHUM));

        assertThat(t.linhas()).isEmpty();
        verify(indicadores, never()).doPeriodo(any(), any(), any(), any());
    }

    @Test
    void minimoComparaSemArredondar() {
        assertThat(RelatoriosService.abaixoDe(null, 0, 0)).isTrue();
        assertThat(RelatoriosService.abaixoDe(75, 0, 0)).as("sem dias letivos não entra").isFalse();
        assertThat(RelatoriosService.abaixoDe(75, 2, 3)).isTrue();
        assertThat(RelatoriosService.abaixoDe(75, 3, 4)).isFalse();
    }

    private void linhas(Long escolaId, Long turmaId, boolean truncada, PresencaCoreDto... linhas) {
        when(indicadores.doPeriodo(INICIO, HOJE, escolaId, turmaId)).thenReturn(new ResultadoCache<>(
                new ColecaoPaginada<>(new ArrayList<>(List.of(linhas)), 1, truncada), Instant.now(), false));
    }

    private static PresencaCoreDto p(long aluno, long escola, String situacao) {
        return new PresencaCoreDto("1", new RefCoreDto(aluno, "Fictício " + aluno), escola, "2026-12-15", situacao, null, null, null);
    }

    private static AlunoResumo aluno(long id, String nome, String serie, Long escolaId) {
        return new AlunoResumo(id, nome, "AF", 30L, "Turma 30", serie, "Matutino", 2026, "Escola Fictícia " + escolaId,
                escolaId, null, null);
    }
}
