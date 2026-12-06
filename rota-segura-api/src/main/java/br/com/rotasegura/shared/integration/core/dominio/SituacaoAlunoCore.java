package br.com.rotasegura.shared.integration.core.dominio;

/** Situação do aluno ({@code AlunoResource.situacao}). Valores conforme {@code docs/core-openapi.json}. */
public enum SituacaoAlunoCore implements ValorDoCore {
    ATIVO("ativo"),
    INATIVO("inativo");

    private final String valorNoCore;

    SituacaoAlunoCore(String valorNoCore) {
        this.valorNoCore = valorNoCore;
    }

    @Override
    public String valorNoCore() {
        return valorNoCore;
    }

    @Override
    public String dominio() {
        return "aluno.situacao";
    }
}
