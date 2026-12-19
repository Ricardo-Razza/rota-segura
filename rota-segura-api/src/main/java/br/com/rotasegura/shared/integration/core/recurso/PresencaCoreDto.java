package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Uma linha de {@code GET /frequencia} do CORE (um aluno num dia): só o que o painel usa.
 *
 * @param id              a linha, usada para ajustar a presença à mão; texto, como no OpenAPI
 * @param dia             o dia, em ISO 8601
 * @param situacao        como vem do CORE; lida por {@code DominiosDoCore} com {@code SituacaoPresencaCore}
 * @param minutosAtraso   só em atraso; texto, como no OpenAPI
 * @param primeiraLeitura primeira leitura do aluno no dia, como vem do CORE
 * @param ajustadoEm      quando a linha foi ajustada à mão; nulo se está como o CORE calculou
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PresencaCoreDto(String id, RefCoreDto aluno, Long escolaId, String dia, String situacao,
                              String minutosAtraso, String primeiraLeitura, String ajustadoEm) {

    @Override
    public String toString() {
        return "PresencaCoreDto[aluno=" + (aluno == null ? null : aluno.id()) + "]";
    }
}
