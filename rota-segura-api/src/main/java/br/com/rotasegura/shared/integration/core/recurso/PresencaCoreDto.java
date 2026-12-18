package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Uma linha de {@code GET /frequencia} do CORE (um aluno num dia): só o que o painel usa.
 *
 * @param dia      o dia, em ISO 8601
 * @param situacao como vem do CORE; lida por {@code DominiosDoCore} com {@code SituacaoPresencaCore}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PresencaCoreDto(RefCoreDto aluno, Long escolaId, String dia, String situacao) {

    @Override
    public String toString() {
        return "PresencaCoreDto[aluno=" + (aluno == null ? null : aluno.id()) + "]";
    }
}
