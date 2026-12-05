package br.com.rotasegura.shared.integration.core.dominio;

/** Escopo de um perfil do {@code /v1/me} ({@code PerfilResource.escopo}). Valores conforme {@code docs/core-openapi.json}. */
public enum EscopoPerfilCore implements ValorDoCore {
    REDE("rede"),
    ESCOLA("escola"),
    PROPRIO("proprio");

    private final String valorNoCore;

    EscopoPerfilCore(String valorNoCore) {
        this.valorNoCore = valorNoCore;
    }

    @Override
    public String valorNoCore() {
        return valorNoCore;
    }

    @Override
    public String dominio() {
        return "perfil.escopo";
    }
}
