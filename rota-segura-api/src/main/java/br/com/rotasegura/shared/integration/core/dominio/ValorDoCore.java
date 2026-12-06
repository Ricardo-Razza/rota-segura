package br.com.rotasegura.shared.integration.core.dominio;

/**
 * Enum que representa um conjunto de valores de domínio do CORE. O CORE envia os valores em minúsculo e snake_case
 * (ex.: {@code sabado_letivo}); o painel usa as constantes em maiúsculo. A conversão acontece só no
 * {@link DominiosDoCore}.
 */
public interface ValorDoCore {

    /** O valor exatamente como o CORE envia (ex.: {@code sabado_letivo}). */
    String valorNoCore();

    /**
     * Nome curto do domínio (ex.: {@code calendario.tipo}), usado no alerta de configuração. Igual em todas as
     * constantes do enum; no máximo 18 caracteres.
     */
    String dominio();
}
