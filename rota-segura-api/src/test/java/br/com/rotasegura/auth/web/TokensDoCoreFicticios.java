package br.com.rotasegura.auth.web;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;

/** Chaves RSA geradas na hora e tokens no formato do CORE. Nada aqui é chave ou dado real. */
public final class TokensDoCoreFicticios {

    public static final String EMISSOR = "https://core-ficticio.invalid";
    public static final String CAMINHO_JWKS = "/.well-known/jwks.json";

    private TokensDoCoreFicticios() {
    }

    public static RSAKey novaChave(String kid) {
        try {
            return new RSAKeyGenerator(2048).keyID(kid).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Corpo do JWKS com as chaves públicas informadas. */
    public static String jwks(RSAKey... chaves) {
        return new JWKSet(Arrays.stream(chaves).map(c -> (com.nimbusds.jose.jwk.JWK) c.toPublicJWK()).toList())
                .toString();
    }

    /** Token de gestão do CORE: gestor escolar das escolas 3 e 5, válido por 15 min. */
    public static String token(RSAKey chave, Consumer<JWTClaimsSet.Builder> ajuste) {
        Instant agora = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(EMISSOR)
                .audience(List.of("core", "transporte"))
                .subject("42")
                .jwtID("jti-ficticio")
                .issueTime(Date.from(agora))
                .notBeforeTime(Date.from(agora))
                .expirationTime(Date.from(agora.plus(Duration.ofMinutes(15))))
                .claim("sid", "sessao-ficticia")
                .claim("tipo", "gestao")
                .claim("perfis", List.of("gestor_escolar"))
                .claim("permissoes", List.of("alunos.ver", "frequencia.ver"))
                .claim("rede_id", 1)
                .claim("escolas", List.of(3, 5));
        ajuste.accept(claims);
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(chave.getKeyID()).build(),
                    claims.build());
            jwt.sign(new RSASSASigner(chave));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String token(RSAKey chave) {
        return token(chave, c -> {
        });
    }
}
