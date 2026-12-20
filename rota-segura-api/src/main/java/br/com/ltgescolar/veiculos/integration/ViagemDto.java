package br.com.ltgescolar.veiculos.integration;

import java.time.Instant;

/**
 * Uma viagem do rastreador: trecho em que o ônibus andou, entre duas paradas. Campo que a fonte não informa vem nulo.
 * Os endereços de partida e chegada não entram: mostrariam por onde a rota passa.
 */
public record ViagemDto(Instant partida, Instant chegada, Long duracaoSegundos, Double distanciaMetros,
                        Double velocidadeMediaKmh, Double velocidadeMaximaKmh) {
}
