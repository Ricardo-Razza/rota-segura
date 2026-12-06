package br.com.rotasegura.auth.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Validação do JWT do CORE (RS256) pela chave pública publicada no JWKS, sem segredo compartilhado.
 * Com {@code jwks-uri} vazio, o painel só aceita o token próprio (login antigo).
 *
 * @param emissor    {@code iss} esperado (ex.: {@code https://core-hml.kntsys.com.br})
 * @param jwksUri    endereço do JWKS (ex.: {@code https://core-hml.kntsys.com.br/.well-known/jwks.json})
 * @param audiencia  valor que precisa estar em {@code aud}. O CORE ainda não tem um {@code aud} do painel de
 *                   gestão; até ter, vale {@code core}
 */
@ConfigurationProperties("rota-segura.core.jwt")
public record JwtDoCoreProperties(String emissor, String jwksUri, @DefaultValue("core") String audiencia) {

    public JwtDoCoreProperties {
        if (temTexto(jwksUri) && !temTexto(emissor)) {
            throw new IllegalStateException("rota-segura.core.jwt.emissor (ROTA_CORE_JWT_EMISSOR) é obrigatório"
                    + " quando o JWKS do CORE está configurado.");
        }
    }

    /** O painel aceita o token do CORE. */
    public boolean ativo() {
        return temTexto(jwksUri);
    }

    private static boolean temTexto(String valor) {
        return valor != null && !valor.isBlank();
    }
}
