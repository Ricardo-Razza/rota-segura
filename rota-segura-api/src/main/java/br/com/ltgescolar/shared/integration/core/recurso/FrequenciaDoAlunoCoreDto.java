package br.com.ltgescolar.shared.integration.core.recurso;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Um dia de {@code GET /v1/alunos/{aluno}/frequencia}: um item por dia útil e sábado com aula, até hoje.
 *
 * @param data      o dia ({@code AAAA-MM-DD})
 * @param marca     como vem do CORE; lida por {@code DominiosDoCore} com {@code MarcaFrequenciaCore}. Nula quando o dia
 *                  tem aula e ainda não foi consolidado
 * @param entradaEm a entrada do aluno no dia, como vem do CORE; nula sem presença
 * @param atrasoMin minutos de atraso; só na marca {@code atraso}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record FrequenciaDoAlunoCoreDto(String data, String marca, String entradaEm, Long atrasoMin) {
}
