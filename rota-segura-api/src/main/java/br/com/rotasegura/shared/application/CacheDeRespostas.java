package br.com.rotasegura.shared.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cache curto das respostas já montadas para as telas ao vivo (resumo, frota, presença).
 *
 * <p>Cada evento ao vivo faz todas as telas abertas recarregarem ao mesmo tempo; sem este cache, dez telas
 * abertas são dez cálculos iguais. A chave inclui o escopo do usuário (com o id dele), então nada é
 * compartilhado entre usuários. Pedidos iguais simultâneos esperam um único cálculo. Erros não ficam em cache.
 *
 * <p>Qualquer evento publicado na {@link CentralDeEventos} limpa tudo: a recarga que o evento provoca já vê
 * o dado novo, e só as recargas seguintes (das outras telas) aproveitam o cálculo.
 */
@Component
public class CacheDeRespostas {

    private final Duration ttl;
    private final MeterRegistry metricas;
    /** Um cache por tela: um cálculo pode chamar outro sem disputar a mesma trava do Caffeine. */
    private final Map<String, Cache<Object, CompletableFuture<Object>>> porTela = new ConcurrentHashMap<>();

    public CacheDeRespostas(@Value("${rota-segura.cache.respostas-ttl:5s}") Duration ttl,
                            CentralDeEventos eventos, MeterRegistry metricas) {
        this.ttl = ttl;
        this.metricas = metricas;
        eventos.aoPublicar(evento -> invalidar());
    }

    /**
     * Devolve a resposta guardada para (tela, chave) ou monta, guarda e devolve.
     *
     * @param chave tudo o que muda a resposta: escopo do usuário, filtros, paginação
     */
    @SuppressWarnings("unchecked")
    public <T> T obter(String tela, List<?> chave, Supplier<T> montar) {
        if (ttl.isZero() || ttl.isNegative()) {
            return montar.get();
        }
        Cache<Object, CompletableFuture<Object>> cache = cache(tela);
        // O cálculo roda fora de qualquer trava do Caffeine: com virtual threads (Java 21), esperar rede dentro
        // de um bloco synchronized prenderia a thread real. Quem chega junto espera o mesmo futuro.
        CompletableFuture<Object> meu = new CompletableFuture<>();
        CompletableFuture<Object> existente = cache.getIfPresent(chave); // conta acerto/erro na métrica
        if (existente == null) {
            existente = cache.asMap().putIfAbsent(chave, meu);
        }
        if (existente != null) {
            return (T) aguardar(existente);
        }
        try {
            T valor = montar.get();
            meu.complete(valor);
            if (valor == null) {
                cache.asMap().remove(chave, meu);
            }
            return valor;
        } catch (RuntimeException | Error e) {
            cache.asMap().remove(chave, meu);
            meu.completeExceptionally(e);
            throw e;
        }
    }

    public void invalidar() {
        porTela.values().forEach(Cache::invalidateAll);
    }

    private static Object aguardar(CompletableFuture<Object> futuro) {
        try {
            return futuro.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException r) {
                throw r;
            }
            if (e.getCause() instanceof Error erro) {
                throw erro;
            }
            throw e;
        }
    }

    private Cache<Object, CompletableFuture<Object>> cache(String tela) {
        return porTela.computeIfAbsent(tela, nome -> {
            Cache<Object, CompletableFuture<Object>> novo = Caffeine.newBuilder()
                    .expireAfterWrite(ttl)
                    .maximumSize(2_000)
                    .recordStats()
                    .build();
            CaffeineCacheMetrics.monitor(metricas, novo, "rota.respostas." + nome);
            return novo;
        });
    }
}
