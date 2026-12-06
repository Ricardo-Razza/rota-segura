package br.com.rotasegura.shared.integration.core.dominio;

/** Turno da turma e do calendário, pelo nome ({@code turno.nome}). Valores conforme {@code docs/core-openapi.json}. */
public enum TurnoCore implements ValorDoCore {
    MATUTINO("matutino"),
    VESPERTINO("vespertino"),
    NOTURNO("noturno"),
    INTEGRAL("integral");

    private final String valorNoCore;

    TurnoCore(String valorNoCore) {
        this.valorNoCore = valorNoCore;
    }

    @Override
    public String valorNoCore() {
        return valorNoCore;
    }

    @Override
    public String dominio() {
        return "turno";
    }
}
