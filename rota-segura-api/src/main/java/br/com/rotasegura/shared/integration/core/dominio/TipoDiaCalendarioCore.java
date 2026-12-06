package br.com.rotasegura.shared.integration.core.dominio;

/** Tipo do dia no calendário escolar ({@code DiaCalendarioResource.tipo}). Valores conforme {@code docs/core-openapi.json}. */
public enum TipoDiaCalendarioCore implements ValorDoCore {
    LETIVO("letivo"),
    FERIADO("feriado"),
    RECESSO("recesso"),
    SABADO_LETIVO("sabado_letivo"),
    EVENTO("evento"),
    SUSPENSO("suspenso");

    private final String valorNoCore;

    TipoDiaCalendarioCore(String valorNoCore) {
        this.valorNoCore = valorNoCore;
    }

    @Override
    public String valorNoCore() {
        return valorNoCore;
    }

    @Override
    public String dominio() {
        return "calendario.tipo";
    }
}
