package br.com.rotasegura.dashboard.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.rotasegura.dashboard.integration.IndicadoresDoCore;
import br.com.rotasegura.jornada.application.JornadaService;
import br.com.rotasegura.shared.application.CentralDeEventos;
import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.recurso.IndicadoresDiaCoreDto;
import br.com.rotasegura.shared.integration.fonte.Fonte;
import br.com.rotasegura.shared.integration.fonte.FontesDeDadosProperties;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class IndicadoresAoVivoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 14);

    private final IndicadoresDoCore indicadores = mock(IndicadoresDoCore.class);
    private final JornadaService jornadas = mock(JornadaService.class);
    private final CentralDeEventos eventos = mock(CentralDeEventos.class);

    private IndicadoresAoVivo aoVivo(Fonte presenca) {
        when(jornadas.hoje()).thenReturn(HOJE);
        return new IndicadoresAoVivo(new FontesDeDadosProperties(presenca, presenca, presenca, presenca, false),
                indicadores, jornadas, eventos);
    }

    @Test
    void avisaSoQuandoOsNumerosMudam() {
        var aoVivo = aoVivo(Fonte.CORE);
        when(indicadores.dia(HOJE, null)).thenReturn(dia("08:00"), dia("08:00"), dia("08:01"));

        aoVivo.verificar(); // primeira leitura: só guarda
        aoVivo.verificar(); // igual: nada
        aoVivo.verificar(); // mudou: avisa

        verify(eventos, times(1)).publicar(eq("presenca.atualizada"), any(), isNull(), isNull(), eq(false));
    }

    @Test
    void comAPresencaDaPocNaoConsultaOCore() {
        aoVivo(Fonte.POC).verificar();

        verifyNoInteractions(indicadores, eventos);
    }

    @Test
    void falhaDoCoreNaoDerrubaOCiclo() {
        var aoVivo = aoVivo(Fonte.CORE);
        when(indicadores.dia(HOJE, null)).thenThrow(new IllegalStateException("fora do ar"));

        aoVivo.verificar();

        verify(eventos, never()).publicar(any(), any(), any(), any(), anyBoolean());
    }

    private static ResultadoCache<IndicadoresDiaCoreDto> dia(String hora) {
        return new ResultadoCache<>(new IndicadoresDiaCoreDto("2026-12-14", List.of(),
                "2026-12-14T" + hora + ":00-03:00"), Instant.now(), false);
    }
}
