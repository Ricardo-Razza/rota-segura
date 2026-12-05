package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Resposta de {@code GET /veiculos/{id}/posicao}. {@code posicao} vem nula quando o veículo não tem rastreador ou
 * o rastreador ainda não mandou posição ({@code situacao}: {@code sem_rastreador}, {@code sem_posicao}...).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PosicaoCoreDto(String situacao, Posicao posicao) {

    /** Velocidade em km/h e direção em graus, como o CORE manda. */
    @JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Posicao(Double latitude, Double longitude, String dataHora, Double velocidadeKmh,
                          Integer direcaoGraus, Boolean emMovimento, Boolean valida) {
    }
}
