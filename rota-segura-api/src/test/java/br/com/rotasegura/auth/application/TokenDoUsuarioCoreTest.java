package br.com.rotasegura.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.rotasegura.shared.integration.core.ClienteCoreProperties;
import br.com.rotasegura.shared.integration.core.TokenCore;
import br.com.rotasegura.shared.integration.core.TokenDeServicoCore;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class TokenDoUsuarioCoreTest {

    private final TokenDoUsuarioCore tokens = new TokenDoUsuarioCore(new TokenDeServicoCore(
            new ClienteCoreProperties("http://core.invalid/api/v1", "token-de-servico-ficticio",
                    Duration.ofSeconds(1), Duration.ofSeconds(1), 1, 1)));

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    private static void logado(String emissor) {
        Jwt jwt = Jwt.withTokenValue("jwt-do-usuario-ficticio").header("alg", "RS256")
                .claim("iss", emissor).subject("42").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    void usuarioDoCoreUsaOProprioTokenComCacheSeparado() {
        logado("https://core.invalid");
        TokenCore token = tokens.tokenAtual();
        assertThat(token.valor()).isEqualTo("jwt-do-usuario-ficticio");
        assertThat(token.identidade()).isEqualTo("usuario:42");
        assertThat(token.servico()).isFalse();
    }

    @Test
    void semUsuarioOuComLoginAntigoUsaOTokenDeServico() {
        assertThat(tokens.tokenAtual().valor()).isEqualTo("token-de-servico-ficticio");
        logado(TokenService.EMISSOR);
        assertThat(tokens.tokenAtual().servico()).isTrue();
    }
}
