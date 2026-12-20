package br.com.ltgescolar.shared.integration.core;

import br.com.ltgescolar.shared.integration.CacheProperties;
import br.com.ltgescolar.shared.integration.ChamadaResiliente;
import br.com.ltgescolar.shared.integration.core.dominio.DominiosDoCore;
import br.com.ltgescolar.shared.integration.core.dominio.PendenciasDeDominioCore;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Peças reais do acesso ao CORE (cliente, cache, resiliência, domínios) apontadas para um CORE falso (WireMock),
 * com token de serviço fictício. Para testar os adaptadores {@code ...DoCore} sem subir o Spring.
 */
public final class CoreFalso {

    public final ClienteCore cliente;
    public final PendenciasDeDominioCore pendencias = new PendenciasDeDominioCore(Clock.systemUTC());
    public final DominiosDoCore dominios = new DominiosDoCore(pendencias);

    /** @param baseUrl raiz do WireMock; o cliente chama {@code <baseUrl>/api/v1/...} */
    public CoreFalso(String baseUrl) {
        var props = new ClienteCoreProperties(baseUrl + "/api/v1", "token-de-servico-ficticio",
                // Folga para o primeiro pedido num runner lento do CI: com 500 ms o teste falhava sem motivo.
                Duration.ofSeconds(5), Duration.ofSeconds(5), 20, 100);
        var retries = RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(1)
                .retryExceptions(HttpServerErrorException.class, ResourceAccessException.class)
                .build());
        var circuitos = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .recordExceptions(HttpServerErrorException.class, ResourceAccessException.class)
                .build());
        var cache = new CacheProperties(Duration.ofMinutes(10), Duration.ofSeconds(30), Duration.ofHours(24),
                Duration.ofMinutes(30));
        var chamada = new ChamadaResiliente(circuitos, retries, cache, Clock.systemUTC(), new SimpleMeterRegistry());
        RestClient restClient = new ClienteCoreConfig().coreRestClient(RestClient.builder(), props, new ObjectMapper());
        cliente = new ClienteCore(restClient, chamada, new TokenDeServicoCore(props), props);
    }
}
