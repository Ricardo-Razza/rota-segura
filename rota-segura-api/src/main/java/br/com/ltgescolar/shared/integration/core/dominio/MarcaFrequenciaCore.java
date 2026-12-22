package br.com.ltgescolar.shared.integration.core.dominio;

/**
 * Marca de um dia na frequência do aluno ({@code GET /v1/alunos/{aluno}/frequencia}, campo {@code marca}). Valores
 * conforme {@code docs/core-openapi.json}; a marca nula (dia ainda sem consolidação) não é um valor deste enum.
 */
public enum MarcaFrequenciaCore implements ValorDoCore {
    PRESENCA("presenca"),
    ATRASO("atraso"),
    FALTA("falta"),
    SEM_AULA("sem_aula");

    private final String valorNoCore;

    MarcaFrequenciaCore(String valorNoCore) {
        this.valorNoCore = valorNoCore;
    }

    @Override
    public String valorNoCore() {
        return valorNoCore;
    }

    @Override
    public String dominio() {
        return "frequencia.marca";
    }
}
