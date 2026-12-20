package br.com.ltgescolar.jornada.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.ltgescolar.alunos.application.AlunoResumo;
import br.com.ltgescolar.alunos.application.CatalogoAlunosService;
import br.com.ltgescolar.auth.application.EscopoService;
import br.com.ltgescolar.auth.domain.Escopo;
import br.com.ltgescolar.auth.domain.Perfil;
import br.com.ltgescolar.jornada.domain.EstadoJornada;
import br.com.ltgescolar.jornada.domain.JornadaDoDia;
import br.com.ltgescolar.presenca.application.CalendarioLetivo;
import br.com.ltgescolar.presenca.integration.IndicadoresDoCore;
import br.com.ltgescolar.shared.erro.AcessoNegadoException;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import br.com.ltgescolar.shared.integration.core.dominio.DominiosDoCore;
import br.com.ltgescolar.shared.integration.core.dominio.PendenciasDeDominioCore;
import br.com.ltgescolar.shared.integration.core.recurso.PresencaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.RefCoreDto;
import br.com.ltgescolar.shared.integration.fonte.Fonte;
import br.com.ltgescolar.shared.integration.fonte.FontesDeDadosProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Ficha do aluno com a presença no CORE: dias vindos das linhas da turma, escopo pela matrícula. Dados fictícios. */
class JornadasDoAlunoPeloCoreTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 15);

    private final IndicadoresDoCore indicadores = mock(IndicadoresDoCore.class);
    private final EscopoService escopo = mock(EscopoService.class);
    private final LeiturasDaApi leituras = mock(LeiturasDaApi.class);
    private final JornadaService jornadas = mock(JornadaService.class);
    private JornadasPainelService service;

    @BeforeEach
    void montar() {
        when(jornadas.hoje()).thenReturn(HOJE);
        CatalogoAlunosService catalogo = mock(CatalogoAlunosService.class);
        when(catalogo.doAno(any(), anyInt())).thenReturn(List.of(aluno(1, 30L, 3L), aluno(2, null, null)));
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.ADMIN, Set.of(), Set.of()));
        service = new JornadasPainelService(jornadas, mock(VisaoDoDiaService.class), leituras, escopo,
                mock(CalendarioLetivo.class), new FontesDeDadosProperties(Fonte.CORE, Fonte.CORE, Fonte.CORE,
                Fonte.CORE, false), indicadores, new DominiosDoCore(new PendenciasDeDominioCore(Clock.systemUTC())),
                catalogo);
    }

    @Test
    void diasDoAlunoVemDasLinhasDaTurmaComARegraDoCore() {
        when(indicadores.doPeriodo(HOJE.minusDays(4), HOJE, 3L, 30L)).thenReturn(linhas(
                p(1, "2026-12-11", "presente"), p(1, "2026-12-14T00:00:00-03:00", "atraso"),
                p(1, "2026-12-15", "ausente"), p(1, "2026-12-12", "saida_antecipada"),
                p(7, "2026-12-11", "ausente"), p(1, "2026-12-13", "valor_novo")));

        List<JornadaDoDia> dias = service.doAluno(1, HOJE.minusDays(4), HOJE.plusDays(3));

        assertThat(dias).extracting(JornadaDoDia::data).containsExactly(LocalDate.of(2026, 12, 11),
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 14), HOJE);
        assertThat(dias).extracting(JornadaDoDia::estado).containsExactly(EstadoJornada.NA_ESCOLA,
                EstadoJornada.NA_ESCOLA, EstadoJornada.NA_ESCOLA, EstadoJornada.AUSENTE);
        assertThat(dias).allSatisfy(d -> {
            assertThat(d.alunoId()).isEqualTo(1);
            assertThat(d.tempoTrajetoMin()).isNull();
            assertThat(d.semHorarios()).isTrue();
        });
        verify(jornadas, never()).doAlunoNoPeriodo(anyLong(), any());
    }

    @Test
    void diaLevaALinhaDoCoreParaOAjuste() {
        when(indicadores.doPeriodo(HOJE, HOJE, 3L, 30L)).thenReturn(linhas(new PresencaCoreDto("55",
                new RefCoreDto(1L, "Fictício"), 3L, "2026-12-15", "atraso", "12", "2026-12-15T07:42:00-03:00",
                "2026-12-15T09:00:00-03:00")));

        assertThat(service.doAluno(1, HOJE, HOJE)).singleElement().extracting(JornadaDoDia::presenca)
                .isEqualTo(new JornadaDoDia.PresencaFechada(55L, "atraso", 12L, "2026-12-15T07:42:00-03:00", true));
    }

    @Test
    void alunoSemEscolaNemTurmaNoCadastroNaoVarreARede() {
        assertThat(service.doAluno(2, HOJE.minusDays(2), HOJE)).isEmpty();
        verifyNoInteractions(indicadores);
    }

    @Test
    void periodoNoFuturoNaoConsultaOCore() {
        assertThat(service.doAluno(1, HOJE.plusDays(1), HOJE.plusDays(2))).isEmpty();
        verifyNoInteractions(indicadores);
    }

    @Test
    void hojeSoTemSituacaoDepoisQueOCoreFechaODia() {
        when(indicadores.doPeriodo(HOJE, HOJE, 3L, 30L)).thenReturn(linhas(p(7, "2026-12-15", "presente")))
                .thenReturn(linhas(p(1, "2026-12-15", "presente")));

        assertThat(service.deHoje(1)).as("sem a linha do aluno não se afirma falta").isEmpty();
        assertThat(service.deHoje(1)).get().extracting(JornadaDoDia::estado).isEqualTo(EstadoJornada.NA_ESCOLA);
        verify(jornadas, never()).doAluno(anyLong(), any());
    }

    @Test
    void diretorAbreAFichaPelaEscolaDaMatriculaSemUsarLeiturasDaPoc() {
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.DIRETOR, Set.of(3L), Set.of()));

        service.exigirAlunoNoEscopo(1);

        assertThatThrownBy(() -> service.exigirAlunoNoEscopo(2)).isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> service.exigirAlunoNoEscopo(99)).isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(leituras);
    }

    @Test
    void diretorDeOutraEscolaNaoAbreAFicha() {
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.DIRETOR, Set.of(4L), Set.of()));

        assertThatThrownBy(() -> service.doAluno(1, HOJE, HOJE)).isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(indicadores);
    }

    private static ResultadoCache<ColecaoPaginada<PresencaCoreDto>> linhas(PresencaCoreDto... itens) {
        return new ResultadoCache<>(new ColecaoPaginada<>(List.of(itens), 1, false), Instant.now(), false);
    }

    private static PresencaCoreDto p(long aluno, String dia, String situacao) {
        return new PresencaCoreDto("1", new RefCoreDto(aluno, "Fictício " + aluno), 3L, dia, situacao, null, null, null);
    }

    private static AlunoResumo aluno(long id, Long turmaId, Long escolaId) {
        return new AlunoResumo(id, "Aluno Fictício " + id, "AF", turmaId, "Turma", "5º ano", "Matutino", 2026,
                "Escola Fictícia", escolaId, null, null);
    }
}
