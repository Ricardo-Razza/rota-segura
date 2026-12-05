package br.com.rotasegura.shared.integration;

/**
 * Recurso de uma API externa (PoC ou CORE) com circuit breaker, retry e cache próprios.
 * O {@link #nome()} identifica as instâncias do Resilience4j e precisa ser único entre todas as APIs.
 */
public interface RecursoProtegido {

    /** Nome usado nas instâncias do Resilience4j, nas métricas e nas chaves de cache. */
    String nome();

    /** Recursos de tempo real usam o TTL curto de cache. */
    boolean tempoReal();
}
