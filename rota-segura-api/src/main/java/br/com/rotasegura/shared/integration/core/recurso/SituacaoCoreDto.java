package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** {@code GET /situacao} do CORE (rota pública): confirma que o CORE está no ar e qual versão responde. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SituacaoCoreDto(String sistema, String versao, String ambiente, String dataHora) {
}
