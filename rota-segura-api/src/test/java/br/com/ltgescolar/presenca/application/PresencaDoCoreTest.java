package br.com.ltgescolar.presenca.application;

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
import br.com.ltgescolar.auth.application.EscopoService;
import br.com.ltgescolar.auth.domain.Escopo;
import br.com.ltgescolar.auth.domain.Perfil;
import br.com.ltgescolar.jornada.application.JornadaService;
import br.com.ltgescolar.jornada.application.VisaoDoDiaService;
import br.com.ltgescolar.jornada.domain.EstadoJornada;
import br.com.ltgescolar.presenca.application.PresencaService.FrequenciaDoDia;
import br.com.ltgescolar.presenca.integration.IndicadoresDoCore;
import br.com.ltgescolar.presenca.integration.IndicadoresDoCore.Agrupar;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import br.com.ltgescolar.shared.integration.core.recurso.FrequenciaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.IndicadoresDiaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.IndicadoresDiaCoreDto.Consolidado;
import br.com.ltgescolar.shared.integration.core.recurso.IndicadoresDiaCoreDto.EscolaDia;
import br.com.ltgescolar.shared.integration.core.recurso.PresencaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.RefCoreDto;
import br.com.ltgescolar.shared.integration.fonte.Fonte;
import br.com.ltgescolar.shared.integration.fonte.FontesDeDadosProperties;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Presença com a fonte no CORE: contagem dos indicadores e nomes só do dia fechado. Dados fictícios. */
class PresencaDoCoreTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 15);
    private static final LocalDate ONTEM = HOJE.minusDays(1);

    private final IndicadoresDoCore indicadores = mock(IndicadoresDoCore.class);
    private final CatalogoAlunosService catalogo = mock(CatalogoAlunosService.class);
    private final EscopoService escopo = mock(EscopoService.class);
    private PresencaService service;

    @BeforeEach
    void montar() {
        JornadaService jornadas = mock(JornadaService.class);
        when(jornadas.hoje()).thenReturn(HOJE);
        when(jornadas.agora()).thenReturn(HOJE.atTime(8, 0));
        CalendarioLetivo calendario = mock(CalendarioLetivo.class);
        when(calendario.ehLetivo(HOJE)).thenReturn(true);
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.DIRETOR, Set.of(3L), Set.of()));
        when(catalogo.doAno(any(), eq(2026))).thenReturn(List.of(aluno(1, 30L, "Pré I", 3L), aluno(2, 31L, "5º ano", 3L),
                aluno(9, 40L, "5º ano", 4L)));
        service = new PresencaService(jornadas, mock(VisaoDoDiaService.class), calendario, escopo, catalogo,
                new FontesDeDadosProperties(Fonte.CORE, Fonte.CORE, Fonte.CORE, Fonte.CORE, false), indicadores);
    }

    @Test
    void antesDeFecharODiaMostraSoAContagemDasEscolasDoEscopo() {
        dia(new EscolaDia(ref(3), 40, 30, 35, 5, null), new EscolaDia(ref(4), 20, 20, 0, 0, null));

        var hoje = service.hoje(FiltroAlunos.NENHUM, null, null);

        assertThat(hoje.contagem().esperados()).isEqualTo(40);
        assertThat(hoje.contagem().naEscola()).isEqualTo(30);
        assertThat(hoje.contagem().embarcados()).isEqualTo(5);
        assertThat(hoje.contagem().aguardando()).isEqualTo(10);
        assertThat(hoje.contagem().frequencia()).isEqualByComparingTo("75.0");
        assertThat(hoje.contagem().ausentes()).as("sem dia fechado não se afirma falta").isNull();
        assertThat(hoje.contagem().divergentes()).isNull();
        assertThat(hoje.listaParcial()).isTrue();
        assertThat(hoje.semPresenca().itens()).isEmpty();
        verify(indicadores, never()).ausentes(any(), any(), any());
    }

    @Test
    void comODiaFechadoListaOsAusentesDoEscopoEDoFiltro() {
        dia(new EscolaDia(ref(3), 40, 38, 35, 0, new Consolidado(37, 1, 2)));
        when(indicadores.ausentes(HOJE, null, null)).thenReturn(cache(new ColecaoPaginada<>(List.of(
                new PresencaCoreDto("11", ref(1), 3L, "2026-12-15", "ausente", null, null, null),
                new PresencaCoreDto("12", ref(2), 3L, "2026-12-15", "ausente", null, null, null),
                new PresencaCoreDto("19", ref(9), 4L, "2026-12-15", "ausente", null, null, null)),
                1, false)));

        var todos = service.hoje(FiltroAlunos.NENHUM, null, null);
        var infantil = service.hoje(new FiltroAlunos(null, null, "Pré I", null, null), null, null);

        assertThat(todos.contagem().ausentes()).isEqualTo(2);
        assertThat(todos.contagem().aguardando()).isZero();
        assertThat(todos.listaParcial()).isFalse();
        assertThat(todos.filtroParcial()).isFalse();
        assertThat(todos.semPresenca().itens()).extracting(l -> l.aluno().id()).containsExactly(1L, 2L);
        assertThat(todos.semPresenca().itens()).extracting(l -> l.jornada().estado()).containsOnly(EstadoJornada.AUSENTE);
        assertThat(infantil.semPresenca().itens()).extracting(l -> l.aluno().id()).containsExactly(1L);
        assertThat(infantil.filtroParcial()).as("a contagem continua sendo da escola inteira").isTrue();
    }

    @Test
    void periodoDeQuemERestritoPedeSoAsEscolasDele() {
        when(indicadores.frequencia(HOJE.minusDays(6), HOJE, Agrupar.DIA, 3L, null)).thenReturn(cache(List.of(
                linha("2026-12-15", 40, 30, 2, 8), linha("2026-12-14", 40, 20, 0, 20))));

        var periodo = service.periodo(null, null, FiltroAlunos.NENHUM);

        assertThat(periodo.dias()).extracting(FrequenciaDoDia::data).containsExactly(ONTEM, HOJE);
        assertThat(periodo.dias()).extracting(FrequenciaDoDia::presentes).containsExactly(20L, 32L);
        assertThat(periodo.frequenciaMedia()).isEqualByComparingTo("65.0");
        verify(indicadores, never()).frequencia(any(), any(), any(), eq(null), any());
    }

    @Test
    void periodoDaRedeFazUmaChamadaSoEAvisaQuandoOTurnoNaoEFiltrado() {
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.ADMIN, Set.of(), Set.of()));
        when(indicadores.frequencia(ONTEM, HOJE, Agrupar.DIA, null, 31L))
                .thenReturn(cache(List.of(linha("2026-12-14", 10, 9, 0, 1))));

        var periodo = service.periodo(ONTEM, HOJE.plusDays(5), new FiltroAlunos(null, null, null, 31L, "Matutino"));

        assertThat(periodo.frequenciaMedia()).isEqualByComparingTo("90.0");
        assertThat(periodo.filtroParcial()).isTrue();
    }

    @Test
    void periodoTodoNoFuturoNaoConsultaOCore() {
        var periodo = service.periodo(HOJE.plusDays(1), HOJE.plusDays(3), FiltroAlunos.NENHUM);

        assertThat(periodo.dias()).isEmpty();
        assertThat(periodo.frequenciaMedia()).isNull();
        verify(indicadores, never()).frequencia(any(), any(), any(), any(), any());
    }

    private void dia(EscolaDia... escolas) {
        when(indicadores.dia(HOJE, null)).thenReturn(cache(new IndicadoresDiaCoreDto("2026-12-15", List.of(escolas), null)));
    }

    private static <T> ResultadoCache<T> cache(T valor) {
        return new ResultadoCache<>(valor, Instant.now(), false);
    }

    private static RefCoreDto ref(long id) {
        return new RefCoreDto(id, "Fictício " + id);
    }

    private static FrequenciaCoreDto linha(String dia, int total, int presentes, int atrasos, int ausentes) {
        return new FrequenciaCoreDto(dia, dia, presentes, atrasos, ausentes, 0, total, null);
    }

    private static AlunoResumo aluno(long id, Long turmaId, String serie, Long escolaId) {
        return new AlunoResumo(id, "Aluno Fictício " + id, "AF", turmaId, "Turma " + turmaId, serie, "Matutino",
                2026, "Escola Fictícia " + escolaId, escolaId, null, null);
    }
}
