package br.com.rotasegura.dashboard.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.rotasegura.alertas.application.AlertasService;
import br.com.rotasegura.alunos.application.AlunoResumo;
import br.com.rotasegura.alunos.application.CatalogoAlunosService;
import br.com.rotasegura.alunos.application.FiltroAlunos;
import br.com.rotasegura.auth.application.EscopoService;
import br.com.rotasegura.auth.domain.Escopo;
import br.com.rotasegura.auth.domain.Perfil;
import br.com.rotasegura.dashboard.application.DashboardService.FrequenciaEscola;
import br.com.rotasegura.dashboard.application.DashboardService.FrequenciaEtapa;
import br.com.rotasegura.dashboard.integration.IndicadoresDoCore;
import br.com.rotasegura.dashboard.integration.IndicadoresDoCore.Agrupar;
import br.com.rotasegura.jornada.application.JornadaService;
import br.com.rotasegura.jornada.application.JornadaService.Base;
import br.com.rotasegura.jornada.application.VisaoDoDiaService;
import br.com.rotasegura.presenca.application.CalendarioLetivo;
import br.com.rotasegura.shared.application.CentralDeEventos;
import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.recurso.FrequenciaCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.IndicadoresDiaCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.IndicadoresDiaCoreDto.EscolaDia;
import br.com.rotasegura.shared.integration.core.recurso.RefCoreDto;
import br.com.rotasegura.shared.integration.fonte.Fonte;
import br.com.rotasegura.shared.integration.fonte.FontesDeDadosProperties;
import br.com.rotasegura.veiculos.application.StatusVeiculosService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Dashboard com a presença no CORE: números dos indicadores, sem recalcular a regra. Dados fictícios. */
class DashboardDoCoreTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 14);
    private static final DashboardProperties ETAPAS = new DashboardProperties(Map.of(
            "Infantil", List.of("Pré I"), "Fundamental", List.of("5º ano")));

    private final IndicadoresDoCore indicadores = mock(IndicadoresDoCore.class);
    private final CatalogoAlunosService catalogo = mock(CatalogoAlunosService.class);
    private final CalendarioLetivo calendario = mock(CalendarioLetivo.class);
    private DashboardService service;

    @BeforeEach
    void montar() {
        JornadaService jornadas = mock(JornadaService.class);
        Base base = mock(Base.class);
        when(jornadas.carregarBase()).thenReturn(base);
        when(jornadas.hoje()).thenReturn(HOJE);
        when(jornadas.agora()).thenReturn(HOJE.atTime(8, 0));
        StatusVeiculosService veiculos = mock(StatusVeiculosService.class);
        when(veiculos.status()).thenReturn(new StatusVeiculosService.StatusDosVeiculos(LocalDateTime.now(), Map.of(),
                List.of(), false, false));
        AlertasService alertas = mock(AlertasService.class);
        when(alertas.resumoAtual()).thenReturn(new AlertasService.ResumoAlertas(Map.of(), 2, 0));
        EscopoService escopo = mock(EscopoService.class);
        // Diretor da escola 3: a escola 4 vem do CORE (token de serviço, por exemplo) e não pode aparecer.
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.DIRETOR, Set.of(3L), Set.of()));
        when(calendario.ehLetivo(HOJE)).thenReturn(true);
        when(calendario.letivosAntes(HOJE, 6)).thenReturn(List.of(HOJE.minusDays(10), HOJE.minusDays(3)));
        when(catalogo.doAno(base, 2026)).thenReturn(List.of(
                aluno(1, 30L, "Pré I", 3L), aluno(2, 31L, "5º ano", 3L), aluno(3, 40L, "5º ano", 4L)));

        when(indicadores.dia(HOJE, null)).thenReturn(cache(new IndicadoresDiaCoreDto("2026-12-14", List.of(
                escola(3, 40, 30), escola(4, 20, 20)), "2026-12-14T08:00:00-03:00")));
        when(indicadores.frequencia(eq(LocalDate.of(2026, 1, 1)), eq(HOJE), eq(Agrupar.ESCOLA), any(), any()))
                .thenReturn(cache(List.of(linha("3", 100, 80, 5, 0, "85.0"), linha("4", 10, 10, 0, 0, "100.0"))));
        when(indicadores.frequencia(eq(HOJE.minusDays(10)), eq(HOJE), eq(Agrupar.TURMA), any(), any()))
                .thenReturn(cache(List.of(linha("30", 50, 40, 5, 0, "90.0"), linha("31", 100, 70, 0, 2, "72.0"),
                        linha("40", 10, 10, 0, 0, "100.0"))));

        service = new DashboardService(jornadas, mock(VisaoDoDiaService.class), catalogo, calendario, veiculos,
                alertas, mock(CentralDeEventos.class), escopo, ETAPAS,
                new FontesDeDadosProperties(Fonte.CORE, Fonte.CORE, Fonte.CORE, Fonte.CORE, false), indicadores);
    }

    @Test
    void kpisEFrequenciaDeHojeSoComAsEscolasDoEscopo() {
        var resumo = service.resumo(FiltroAlunos.NENHUM);

        assertThat(resumo.kpis().alunosAtivos()).isEqualTo(40);
        assertThat(resumo.kpis().naEscolaAgora()).isEqualTo(30);
        assertThat(resumo.kpis().frequenciaHoje()).isEqualByComparingTo("75.0");
        assertThat(resumo.kpis().alertasAbertos()).isEqualTo(2);
        assertThat(resumo.frequenciaHojePorEscola()).extracting(FrequenciaEscola::escolaId).containsExactly(3L);
    }

    @Test
    void frequenciaAnualUsaATaxaDoCore() {
        var resumo = service.resumo(FiltroAlunos.NENHUM);

        assertThat(resumo.frequenciaAnualPorEscola()).singleElement().satisfies(f -> {
            assertThat(f.escolaId()).isEqualTo(3L);
            assertThat(f.esperados()).isEqualTo(100);
            assertThat(f.presentes()).isEqualTo(85);
            assertThat(f.frequencia()).isEqualByComparingTo("85.0");
        });
    }

    @Test
    void infantilEFundamentalSomamCadaUmSoAsSuasTurmas() {
        var resumo = service.resumo(FiltroAlunos.NENHUM);

        assertThat(resumo.frequenciaPorEtapa()).extracting(FrequenciaEtapa::etapa, FrequenciaEtapa::esperados,
                        FrequenciaEtapa::presentes)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("Infantil", 50L, 45L),
                        org.assertj.core.groups.Tuple.tuple("Fundamental", 100L, 72L));
        BigDecimal infantil = resumo.frequenciaPorEtapa().stream().filter(e -> e.etapa().equals("Infantil"))
                .findFirst().orElseThrow().frequencia();
        BigDecimal fundamental = resumo.frequenciaPorEtapa().stream().filter(e -> e.etapa().equals("Fundamental"))
                .findFirst().orElseThrow().frequencia();
        assertThat(infantil).isEqualByComparingTo("90.0");
        assertThat(fundamental).isEqualByComparingTo("72.0").isNotEqualByComparingTo(infantil);
    }

    @Test
    void turmaSemSerieConhecidaVaiParaSemEtapa() {
        var etapas = DashboardService.porEtapaDoCore(List.of(linha("50", 10, 9, 0, 0, "90.0")),
                Map.of(50L, "9º ano"), ETAPAS);

        assertThat(etapas).filteredOn(e -> e.etapa().equals(DashboardService.SEM_ETAPA)).singleElement()
                .satisfies(e -> assertThat(e.presentes()).isEqualTo(9));
    }

    private static <T> ResultadoCache<T> cache(T valor) {
        return new ResultadoCache<>(valor, Instant.now(), false);
    }

    private static EscolaDia escola(long id, int matriculados, int chegaram) {
        return new EscolaDia(new RefCoreDto(id, "Escola Fictícia " + id), matriculados, chegaram, chegaram, 0, null);
    }

    private static FrequenciaCoreDto linha(String chave, int total, int presentes, int atrasos, int saidas, String taxa) {
        return new FrequenciaCoreDto(chave, "Fictício " + chave, presentes, atrasos, total - presentes - atrasos - saidas,
                saidas, total, new BigDecimal(taxa));
    }

    private static AlunoResumo aluno(long id, Long turmaId, String serie, Long escolaId) {
        return new AlunoResumo(id, "Aluno Fictício " + id, "AF", turmaId, "Turma " + turmaId, serie, "Matutino",
                2026, "Escola Fictícia " + escolaId, escolaId, null, null);
    }
}
