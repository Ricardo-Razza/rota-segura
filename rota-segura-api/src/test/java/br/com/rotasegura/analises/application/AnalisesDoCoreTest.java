package br.com.rotasegura.analises.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.rotasegura.alertas.domain.AlertaRepository;
import br.com.rotasegura.alunos.application.AlunoResumo;
import br.com.rotasegura.alunos.application.CatalogoAlunosService;
import br.com.rotasegura.analises.application.AnalisesService.Grupo;
import br.com.rotasegura.analises.application.AnalisesService.Ponto;
import br.com.rotasegura.auth.application.EscopoService;
import br.com.rotasegura.auth.domain.Escopo;
import br.com.rotasegura.auth.domain.Perfil;
import br.com.rotasegura.dashboard.application.DashboardProperties;
import br.com.rotasegura.jornada.application.JornadaProperties;
import br.com.rotasegura.jornada.application.JornadaService;
import br.com.rotasegura.jornada.application.JornadaService.Base;
import br.com.rotasegura.presenca.application.CalendarioLetivo;
import br.com.rotasegura.presenca.integration.IndicadoresDoCore;
import br.com.rotasegura.presenca.integration.IndicadoresDoCore.Agrupar;
import br.com.rotasegura.responsaveis.application.VinculosResponsaveisService;
import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.recurso.FrequenciaCoreDto;
import br.com.rotasegura.shared.integration.fonte.Fonte;
import br.com.rotasegura.shared.integration.fonte.FontesDeDadosProperties;
import br.com.rotasegura.veiculos.integration.FonteDeVeiculos;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Análise de frequência com as contagens do CORE. Dados fictícios. */
class AnalisesDoCoreTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 15);
    private static final LocalDate SEGUNDA = LocalDate.of(2026, 12, 14);

    private final IndicadoresDoCore indicadores = mock(IndicadoresDoCore.class);
    private final CatalogoAlunosService catalogo = mock(CatalogoAlunosService.class);
    private final EscopoService escopo = mock(EscopoService.class);
    private AnalisesService service;

    @BeforeEach
    void montar() {
        JornadaService jornadas = mock(JornadaService.class);
        when(jornadas.hoje()).thenReturn(HOJE);
        when(jornadas.agora()).thenReturn(HOJE.atTime(18, 0));
        when(jornadas.carregarBase()).thenReturn(mock(Base.class));
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.ADMIN, Set.of(), Set.of()));
        when(catalogo.doAno(any(), anyInt())).thenReturn(List.of(
                aluno(1, 30L, "Pré I", "Matutino", 3L), aluno(2, 31L, "5º ano", "Vespertino", 3L),
                aluno(3, 31L, "5º ano", "Vespertino", 3L), aluno(4, 40L, "5º ano", "Matutino", 4L)));
        when(indicadores.frequencia(any(), any(), any(), any(), any())).thenReturn(cache(List.of()));
        service = new AnalisesService(jornadas, catalogo, mock(CalendarioLetivo.class),
                mock(VinculosResponsaveisService.class), mock(FonteDeVeiculos.class), mock(AlertaRepository.class), escopo,
                new DashboardProperties(Map.of("Infantil", List.of("Pré I"), "Fundamental", List.of("5º ano"))),
                mock(JornadaProperties.class),
                new FontesDeDadosProperties(Fonte.CORE, Fonte.CORE, Fonte.CORE, Fonte.CORE, false), indicadores);
    }

    @Test
    void daRedeMontaEvolucaoDiaDaSemanaEscolaEtapaETurno() {
        when(indicadores.frequencia(SEGUNDA, HOJE, Agrupar.DIA, null, null)).thenReturn(cache(List.of(
                linha("2026-12-14", 40, 20), linha("2026-12-15", 40, 30))));
        when(indicadores.frequencia(SEGUNDA, HOJE, Agrupar.TURMA, null, null)).thenReturn(cache(List.of(
                linha("30", 20, 18), linha("31", 40, 20), linha("40", 20, 12), linha("99", 10, 10))));
        // Período anterior de mesmo tamanho: 12 e 13/12.
        when(indicadores.frequencia(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 13), Agrupar.DIA, null, null))
                .thenReturn(cache(List.of(linha("2026-12-12", 10, 6))));

        var a = service.frequencia(filtro(SEGUNDA, HOJE, List.of(), null, null, null));

        assertThat(a.frequencia().atual()).isEqualByComparingTo("62.5");
        assertThat(a.frequencia().anterior()).isEqualByComparingTo("60.0");
        assertThat(a.frequencia().variacao()).isEqualByComparingTo("2.5");
        assertThat(a.diasLetivos()).isEqualTo(2);
        assertThat(a.alunosAvaliados()).isEqualTo(4);
        assertThat(a.abaixoDoLimite()).as("sem frequência por aluno não se afirma zero").isNull();
        assertThat(a.serie()).extracting(Ponto::presentes).containsExactly(20L, 30L);
        assertThat(a.porDiaSemana()).extracting(Grupo::rotulo).containsExactly("Seg", "Ter");
        assertThat(a.porEscola()).extracting(Grupo::chave, Grupo::esperados, Grupo::presentes)
                .containsExactly(tuple("3", 60L, 38L), tuple("4", 20L, 12L));
        assertThat(a.porTurno()).extracting(Grupo::rotulo, Grupo::presentes)
                .containsExactly(tuple("Matutino", 30L), tuple("Vespertino", 20L));
    }

    @Test
    void infantilEFundamentalNaoCompartilhamOCalculo() {
        when(indicadores.frequencia(SEGUNDA, HOJE, Agrupar.TURMA, null, null)).thenReturn(cache(List.of(
                linha("30", 20, 18), linha("31", 40, 20))));

        var a = service.frequencia(filtro(SEGUNDA, HOJE, List.of(), null, null, null));

        assertThat(a.porEtapa()).extracting(Grupo::rotulo, g -> g.frequencia().doubleValue())
                .containsExactlyInAnyOrder(tuple("Infantil", 90.0), tuple("Fundamental", 50.0));
    }

    @Test
    void filtroDeEtapaSomaSoAsTurmasDaEtapa() {
        when(indicadores.frequencia(SEGUNDA, HOJE, Agrupar.DIA, null, 31L)).thenReturn(cache(List.of(linha("2026-12-14", 20, 10))));
        when(indicadores.frequencia(SEGUNDA, HOJE, Agrupar.DIA, null, 40L)).thenReturn(cache(List.of(linha("2026-12-14", 20, 14))));

        var a = service.frequencia(filtro(SEGUNDA, HOJE, List.of(), "Fundamental", null, Comparacao.NENHUMA));

        assertThat(a.frequencia().atual()).isEqualByComparingTo("60.0");
        assertThat(a.diasLetivos()).as("o mesmo dia em duas turmas conta uma vez").isEqualTo(1);
        verify(indicadores, never()).frequencia(any(), any(), eq(Agrupar.DIA), any(), eq(30L));
        verify(indicadores, never()).frequencia(any(), any(), eq(Agrupar.DIA), any(), eq(null));
    }

    @Test
    void filtroDeTurmaEDeVariasEscolasVaoParaOCore() {
        service.frequencia(filtro(SEGUNDA, HOJE, List.of(), null, 31L, Comparacao.NENHUMA));
        service.frequencia(filtro(SEGUNDA, HOJE, List.of(3L, 4L), null, null, Comparacao.NENHUMA));

        verify(indicadores).frequencia(SEGUNDA, HOJE, Agrupar.DIA, null, 31L);
        verify(indicadores).frequencia(SEGUNDA, HOJE, Agrupar.DIA, 3L, null);
        verify(indicadores).frequencia(SEGUNDA, HOJE, Agrupar.DIA, 4L, null);
    }

    @Test
    void quemERestritoSoConsultaEVeAsSuasEscolas() {
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.DIRETOR, Set.of(3L), Set.of()));
        when(indicadores.frequencia(SEGUNDA, HOJE, Agrupar.TURMA, null, null)).thenReturn(cache(List.of(
                linha("31", 40, 20), linha("40", 20, 12))));

        var a = service.frequencia(filtro(SEGUNDA, HOJE, List.of(), null, null, Comparacao.NENHUMA));

        assertThat(a.porEscola()).extracting(Grupo::chave).containsExactly("3");
        verify(indicadores).frequencia(SEGUNDA, HOJE, Agrupar.DIA, 3L, null);
        verify(indicadores, never()).frequencia(any(), any(), eq(Agrupar.DIA), eq(null), eq(null));
    }

    @Test
    void muitasTurmasPedemUmaEscolaEmVezDeCentenasDeChamadas() {
        when(catalogo.doAno(any(), anyInt())).thenReturn(LongStream.rangeClosed(1, AnalisesService.MAXIMO_TURMAS + 1)
                .mapToObj(i -> aluno(i, i, "5º ano", "Matutino", 3L)).toList());

        assertThatThrownBy(() -> service.frequencia(filtro(SEGUNDA, HOJE, List.of(), "Fundamental", null, null)))
                .isInstanceOf(RequisicaoInvalidaException.class).hasMessageContaining("escola");
    }

    private static FiltroAnalise filtro(LocalDate inicio, LocalDate fim, List<Long> escolas, String etapa, Long turmaId,
                                        Comparacao comparar) {
        return new FiltroAnalise(inicio, fim, comparar, escolas, etapa, null, turmaId, null, null, null);
    }

    private static <T> ResultadoCache<T> cache(T valor) {
        return new ResultadoCache<>(valor, Instant.now(), false);
    }

    private static FrequenciaCoreDto linha(String chave, int total, int presentes) {
        return new FrequenciaCoreDto(chave, "Fictício " + chave, presentes, 0, total - presentes, 0, total, null);
    }

    private static AlunoResumo aluno(long id, Long turmaId, String serie, String turno, Long escolaId) {
        return new AlunoResumo(id, "Aluno Fictício " + id, "AF", turmaId, "Turma " + turmaId, serie, turno, 2026,
                "Escola Fictícia " + escolaId, escolaId, null, null);
    }
}
