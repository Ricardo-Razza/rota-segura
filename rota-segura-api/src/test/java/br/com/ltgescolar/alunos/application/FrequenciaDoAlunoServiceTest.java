package br.com.ltgescolar.alunos.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.ltgescolar.alunos.application.FrequenciaDoAlunoService.DiaDeFrequencia;
import br.com.ltgescolar.alunos.application.FrequenciaDoAlunoService.Marca;
import br.com.ltgescolar.jornada.application.JornadasPainelService;
import br.com.ltgescolar.presenca.integration.IndicadoresDoCore;
import br.com.ltgescolar.shared.erro.AcessoNegadoException;
import br.com.ltgescolar.shared.erro.RequisicaoInvalidaException;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import br.com.ltgescolar.shared.integration.core.dominio.DominiosDoCore;
import br.com.ltgescolar.shared.integration.core.dominio.PendenciasDeDominioCore;
import br.com.ltgescolar.shared.integration.core.recurso.FrequenciaDoAlunoCoreDto;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Frequência do aluno lida do CORE: o painel só converte a marca. Dados fictícios. */
class FrequenciaDoAlunoServiceTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 12, 14);
    private static final LocalDate FIM = LocalDate.of(2026, 12, 19);

    private final IndicadoresDoCore indicadores = mock(IndicadoresDoCore.class);
    private final JornadasPainelService painel = mock(JornadasPainelService.class);
    private final PendenciasDeDominioCore pendencias = new PendenciasDeDominioCore(Clock.systemUTC());
    private FrequenciaDoAlunoService service;

    @BeforeEach
    void montar() {
        service = new FrequenciaDoAlunoService(indicadores, new DominiosDoCore(pendencias), painel);
    }

    @Test
    void cadaMarcaDoCoreViraAMarcaDoPainelENulaEhPendente() {
        responder(false,
                dia("2026-12-14", "presenca", "2026-12-14T07:10:00-03:00", null),
                dia("2026-12-15", "atraso", "2026-12-15T07:42:00-03:00", 12L),
                dia("2026-12-16", "falta", null, null),
                dia("2026-12-17", "sem_aula", null, null),
                dia("2026-12-18", null, null, null));

        var frequencia = service.doAluno(7, INICIO, FIM);

        assertThat(frequencia.dias()).extracting(DiaDeFrequencia::marca)
                .containsExactly(Marca.PRESENCA, Marca.ATRASO, Marca.FALTA, Marca.SEM_AULA, Marca.PENDENTE);
        assertThat(frequencia.dias().get(1)).isEqualTo(new DiaDeFrequencia(LocalDate.of(2026, 12, 15), Marca.ATRASO,
                "2026-12-15T07:42:00-03:00", 12L));
        assertThat(frequencia.desatualizado()).isFalse();
        verify(painel).exigirAlunoNoEscopo(7);
    }

    @Test
    void marcaDesconhecidaFicaDeForaEViraPendenciaDeDominio() {
        responder(false, dia("2026-12-14", "justificada", null, null), dia("2026-12-15", "falta", null, null));

        var frequencia = service.doAluno(7, INICIO, FIM);

        assertThat(frequencia.dias()).extracting(DiaDeFrequencia::marca).containsExactly(Marca.FALTA);
        assertThat(pendencias.vistasNosUltimos(Duration.ofMinutes(1)))
                .anySatisfy(p -> assertThat(p.dominio()).isEqualTo("frequencia.marca"));
    }

    @Test
    void avisaQuandoOsDadosSaoOsUltimosBons() {
        responder(true, dia("2026-12-14", "presenca", null, null));

        assertThat(service.doAluno(7, INICIO, FIM).desatualizado()).isTrue();
    }

    @Test
    void alunoForaDoEscopoNaoConsultaOCore() {
        doThrow(new AcessoNegadoException("Aluno fora do seu escopo.")).when(painel).exigirAlunoNoEscopo(9);

        assertThatThrownBy(() -> service.doAluno(9, INICIO, FIM)).isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(indicadores);
    }

    @Test
    void periodoAcimaDeUmAnoOuInvertidoEhRecusado() {
        assertThatThrownBy(() -> service.doAluno(7, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 2)))
                .isInstanceOf(RequisicaoInvalidaException.class);
        assertThatThrownBy(() -> service.doAluno(7, FIM, INICIO)).isInstanceOf(RequisicaoInvalidaException.class);
        verifyNoInteractions(indicadores);
    }

    private void responder(boolean desatualizado, FrequenciaDoAlunoCoreDto... dias) {
        when(indicadores.doAluno(anyLong(), any(), any()))
                .thenReturn(new ResultadoCache<>(Arrays.asList(dias), Instant.now(), desatualizado));
    }

    private static FrequenciaDoAlunoCoreDto dia(String data, String marca, String entradaEm, Long atrasoMin) {
        return new FrequenciaDoAlunoCoreDto(data, marca, entradaEm, atrasoMin);
    }
}
