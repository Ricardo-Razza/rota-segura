package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** {@code VeiculoResource} do CORE, só os campos que o painel lê. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record VeiculoCoreDto(Long id, String prefixo, String placa, String marca, String modelo, String cor,
                             Integer capacidade, String rastreador, Boolean ativo) {
}
