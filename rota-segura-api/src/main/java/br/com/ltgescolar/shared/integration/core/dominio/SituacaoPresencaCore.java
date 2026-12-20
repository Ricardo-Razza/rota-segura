package br.com.ltgescolar.shared.integration.core.dominio;

/**
 * Situação de um aluno num dia ({@code PresencaResource.situacao}). Valores conforme o filtro {@code situacao} de
 * {@code GET /v1/frequencia} em {@code docs/core-openapi.json}.
 */
public enum SituacaoPresencaCore implements ValorDoCore {
    PRESENTE("presente"),
    ATRASO("atraso"),
    AUSENTE("ausente"),
    SAIDA_ANTECIPADA("saida_antecipada");

    private final String valorNoCore;

    SituacaoPresencaCore(String valorNoCore) {
        this.valorNoCore = valorNoCore;
    }

    /** A mesma regra da taxa de presença do CORE: presente, atraso e saída antecipada contam como presença. */
    public boolean contaComoPresenca() {
        return this != AUSENTE;
    }

    @Override
    public String valorNoCore() {
        return valorNoCore;
    }

    @Override
    public String dominio() {
        return "frequencia.situacao";
    }
}
