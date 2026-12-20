package br.com.ltgescolar.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.math.BigDecimal;

/**
 * Uma linha de {@code GET /indicadores/frequencia} do CORE.
 *
 * @param chave        o dia, o id da escola ou o id da turma, conforme {@code agrupar}
 * @param taxaPresenca presentes, atrasos e saídas antecipadas sobre o total, em %; nula sem total
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record FrequenciaCoreDto(String chave, String nome, Integer presentes, Integer atrasos, Integer ausentes,
                                Integer saidasAntecipadas, Integer total, BigDecimal taxaPresenca) {

    /** Quem conta como presente na taxa do CORE: presentes, atrasos e saídas antecipadas. */
    public long contamComoPresentes() {
        return (presentes == null ? 0 : presentes) + (atrasos == null ? 0 : atrasos)
                + (saidasAntecipadas == null ? 0 : saidasAntecipadas);
    }
}
