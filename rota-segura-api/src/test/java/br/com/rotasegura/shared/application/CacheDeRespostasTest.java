package br.com.rotasegura.shared.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CacheDeRespostasTest {

    private final CentralDeEventos eventos = new CentralDeEventos(new ObjectMapper());
    private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();
    private final CacheDeRespostas cache = new CacheDeRespostas(Duration.ofMinutes(1), eventos, metricas);
    private final AtomicInteger calculos = new AtomicInteger();

    private String montar() {
        return "resposta-" + calculos.incrementAndGet();
    }

    @Test
    void mesmaChaveReaproveitaOCalculo() {
        assertThat(cache.obter("resumo", List.of(1L, "filtro"), this::montar)).isEqualTo("resposta-1");
        assertThat(cache.obter("resumo", List.of(1L, "filtro"), this::montar)).isEqualTo("resposta-1");
        assertThat(calculos).hasValue(1);
    }

    @Test
    void usuarioOuFiltroDiferenteNaoCompartilham() {
        cache.obter("resumo", List.of(1L, "filtro"), this::montar);
        assertThat(cache.obter("resumo", List.of(2L, "filtro"), this::montar)).isEqualTo("resposta-2");
        assertThat(cache.obter("resumo", List.of(1L, "outro"), this::montar)).isEqualTo("resposta-3");
        assertThat(cache.obter("frota", List.of(1L, "filtro"), this::montar)).isEqualTo("resposta-4");
    }

    @Test
    void eventoPublicadoLimpaTudo() {
        cache.obter("resumo", List.of(1L), this::montar);
        eventos.publicar("presenca.atualizada", Map.of(), null, null, false);
        assertThat(cache.obter("resumo", List.of(1L), this::montar)).isEqualTo("resposta-2");
    }

    @Test
    void erroNaoFicaGuardado() {
        assertThatThrownBy(() -> cache.obter("resumo", List.of(1L), () -> {
            throw new IllegalStateException("CORE fora");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(cache.obter("resumo", List.of(1L), this::montar)).isEqualTo("resposta-1");
    }

    @Test
    void pedidosSimultaneosFazemUmSoCalculo() throws Exception {
        CountDownLatch dentro = new CountDownLatch(1);
        CountDownLatch libera = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> primeiro = executor.submit(() -> cache.obter("resumo", List.of(1L), () -> {
                dentro.countDown();
                aguardar(libera);
                return montar();
            }));
            assertThat(dentro.await(5, TimeUnit.SECONDS)).isTrue();
            Future<String> segundo = executor.submit(() -> cache.obter("resumo", List.of(1L), this::montar));
            libera.countDown();
            assertThat(primeiro.get(5, TimeUnit.SECONDS)).isEqualTo("resposta-1");
            assertThat(segundo.get(5, TimeUnit.SECONDS)).isEqualTo("resposta-1");
        }
        assertThat(calculos).hasValue(1);
    }

    @Test
    void ttlZeroDesliga() {
        CacheDeRespostas desligado = new CacheDeRespostas(Duration.ZERO, eventos, metricas);
        desligado.obter("resumo", List.of(1L), this::montar);
        desligado.obter("resumo", List.of(1L), this::montar);
        assertThat(calculos).hasValue(2);
    }

    @Test
    void acertosAparecemNaMetrica() {
        cache.obter("resumo", List.of(1L), this::montar);
        cache.obter("resumo", List.of(1L), this::montar);
        assertThat(metricas.get("cache.gets").tag("cache", "rota.respostas.resumo").tag("result", "hit")
                .functionCounter().count()).isEqualTo(1.0);
    }

    private static void aguardar(CountDownLatch trava) {
        try {
            trava.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
