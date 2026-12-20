package br.com.ltgescolar.veiculos.integration;

import java.time.Instant;

/**
 * Uma viagem como o rastreador registrou (pode incluir tempo parado que ele não percebeu). Campo que a fonte não informa vem nulo.
 * Os endereços de partida e chegada não entram: mostrariam por onde a rota passa.
 */
public record ViagemDto(Instant partida, Instant chegada, Long duracaoSegundos, Double distanciaMetros,
                        Double velocidadeMediaKmh, Double velocidadeMaximaKmh) {
}
