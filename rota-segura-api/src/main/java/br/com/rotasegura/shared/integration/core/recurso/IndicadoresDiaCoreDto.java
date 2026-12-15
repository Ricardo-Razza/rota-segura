package br.com.rotasegura.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/** {@code GET /indicadores/dia} do CORE: o dia por escola. Só os campos que o painel lê. */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record IndicadoresDiaCoreDto(String dia, List<EscolaDia> escolas, String atualizadoEm) {

    /** @param consolidado frequência consolidada do dia; nula enquanto o CORE não consolidou */
    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record EscolaDia(RefCoreDto escola, Integer matriculados, Integer chegaramNaEscola, Integer embarcaram,
                            Integer emTransito, Consolidado consolidado) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Consolidado(Integer presentes, Integer atrasos, Integer ausentes) {
    }
}
