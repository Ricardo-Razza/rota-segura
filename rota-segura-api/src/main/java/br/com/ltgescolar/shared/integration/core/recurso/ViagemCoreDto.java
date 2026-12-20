package br.com.ltgescolar.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Item de {@code GET /veiculos/{id}/viagens}. O OpenAPI não descreve os campos: conferidos numa resposta da
 * homologação em 2026-12-20. {@code partida}, {@code chegada} (local e endereço) e {@code motorista} também vêm,
 * mas não são lidos: o painel não mostra por onde a rota passa.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ViagemCoreDto(String inicio, String fim, Long duracaoSegundos, Double distanciaMetros,
                            Double velocidadeMediaKmh, Double velocidadeMaximaKmh) {
}
