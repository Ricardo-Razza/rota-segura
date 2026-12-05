package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** {@code MatriculaResource} do CORE. {@code turma} pode vir nula (o CORE manda {@code []} sem a relação). */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MatriculaCoreDto(Long id, TurmaCoreDto turma, Boolean vigente) {
}
