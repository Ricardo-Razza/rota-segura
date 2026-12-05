package br.com.rotasegura.shared.integration.core.dominio;

/** Situação da turma ({@code TurmaResource.situacao}). Valores conforme {@code docs/core-openapi.json}. */
public enum SituacaoTurmaCore implements ValorDoCore {
    INICIADA("iniciada"),
    EM_ANDAMENTO("em_andamento"),
    CONCLUIDA("concluida");

    private final String valorNoCore;

    SituacaoTurmaCore(String valorNoCore) {
        this.valorNoCore = valorNoCore;
    }

    @Override
    public String valorNoCore() {
        return valorNoCore;
    }

    @Override
    public String dominio() {
        return "turma.situacao";
    }
}
