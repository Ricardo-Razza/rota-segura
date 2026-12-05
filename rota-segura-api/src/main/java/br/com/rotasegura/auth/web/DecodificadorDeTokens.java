package br.com.rotasegura.auth.web;

import br.com.rotasegura.auth.application.JwtDoCoreProperties;
import br.com.rotasegura.auth.application.PonteDePerfisCore;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.JWTParser;
import java.text.ParseException;
import java.util.List;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;

/**
 * Aceita dois tokens durante a transição para o login do CORE:
 * <ul>
 *   <li>HS256: o do login antigo do painel (sai no card "Remover login, usuários e escopo próprios");</li>
 *   <li>RS256: o do CORE, com a assinatura conferida pela chave pública do JWKS. O JWKS pode publicar a chave
 *   atual e a anterior; a do {@code kid} do token é buscada (e o JWKS relido) quando aparece uma nova.</li>
 * </ul>
 * O token do CORE ainda precisa ter o emissor e a audiência configurados, {@code tipo = gestao} e um perfil
 * conhecido pela {@link PonteDePerfisCore}.
 */
public class DecodificadorDeTokens implements JwtDecoder {

    private final JwtDecoder proprio;
    private final JwtDecoder doCore;

    DecodificadorDeTokens(JwtDecoder proprio, JwtDecoder doCore) {
        this.proprio = proprio;
        this.doCore = doCore;
    }

    /** Decodificador do CORE, ou nulo se o JWKS não estiver configurado. */
    static JwtDecoder doCore(JwtDoCoreProperties props) {
        if (!props.ativo()) {
            return null;
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(props.jwksUri())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(props.emissor()),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.contains(props.audiencia())),
                new JwtClaimValidator<String>(PonteDePerfisCore.CLAIM_TIPO, PonteDePerfisCore.TIPO_GESTAO::equals),
                comPerfilConhecido()));
        return decoder;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        String algoritmo;
        try {
            algoritmo = JWTParser.parse(token).getHeader().getAlgorithm().getName();
        } catch (ParseException | RuntimeException e) {
            throw new BadJwtException("Token malformado.", e);
        }
        if (JWSAlgorithm.HS256.getName().equals(algoritmo)) {
            return proprio.decode(token);
        }
        if (JWSAlgorithm.RS256.getName().equals(algoritmo) && doCore != null) {
            return doCore.decode(token);
        }
        throw new BadJwtException("Algoritmo de token não aceito.");
    }

    private static OAuth2TokenValidator<Jwt> comPerfilConhecido() {
        OAuth2Error erro = new OAuth2Error("invalid_token", "Perfil do CORE sem acesso ao painel de gestão.", null);
        return jwt -> PonteDePerfisCore.perfil(jwt).isPresent()
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(erro);
    }
}
