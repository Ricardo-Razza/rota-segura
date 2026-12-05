package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** {@code TurmaResource} do CORE, só os campos que o painel lê. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TurmaCoreDto(Long id, Long escolaId, RefCoreDto escola, String serie, String descricao,
                           RefCoreDto turno, Integer anoLetivo, String situacao) {
}
