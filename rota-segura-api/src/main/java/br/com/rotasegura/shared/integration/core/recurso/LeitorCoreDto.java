package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** {@code LeitorResource} do CORE. {@code tipo}: {@code veicular} (embarque) ou {@code escolar} (chegada). */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record LeitorCoreDto(Long id, String descricao, String tipo, RefCoreDto escola, Long veiculoId, String mac) {
}
