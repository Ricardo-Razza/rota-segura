package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * {@code DiaCalendarioResource} do CORE, só os campos que o painel lê. Há uma linha por dia e turno; se o dia conta
 * como letivo é decisão do CORE ({@code cobra_presenca}), não do painel.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record DiaCalendarioCoreDto(String dia, Boolean cobraPresenca) {
}
