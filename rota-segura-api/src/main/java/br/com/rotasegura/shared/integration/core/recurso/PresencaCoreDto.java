package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** Uma linha de {@code GET /frequencia} do CORE (um aluno num dia): só o que o painel usa. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PresencaCoreDto(RefCoreDto aluno, Long escolaId) {

    @Override
    public String toString() {
        return "PresencaCoreDto[aluno=" + (aluno == null ? null : aluno.id()) + "]";
    }
}
