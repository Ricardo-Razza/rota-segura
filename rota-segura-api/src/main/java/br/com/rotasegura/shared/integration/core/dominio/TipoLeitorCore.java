package br.com.rotasegura.shared.integration.core.dominio;

/** Tipo do leitor facial ({@code LeitorResource.tipo}): veicular fica no ônibus (embarque), escolar na escola (chegada). Valores conforme {@code docs/core-openapi.json}. */
public enum TipoLeitorCore implements ValorDoCore {
    VEICULAR("veicular"),
    ESCOLAR("escolar");

    private final String valorNoCore;

    TipoLeitorCore(String valorNoCore) {
        this.valorNoCore = valorNoCore;
    }

    @Override
    public String valorNoCore() {
        return valorNoCore;
    }

    @Override
    public String dominio() {
        return "leitor.tipo";
    }
}
