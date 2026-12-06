package br.com.rotasegura.auth.web;

import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.CAMINHO_JWKS;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.EMISSOR;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.jwks;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.novaChave;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.token;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.rotasegura.BancoDeTeste;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.nimbusds.jose.jwk.RSAKey;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Token do CORE passando pela cadeia inteira do Spring Security, com o JWKS num CORE falso. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTeste.class)
class TokenDoCoreNaApiTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final RSAKey CHAVE = novaChave("core-1");

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry registry) {
        registry.add("rota-segura.core.jwt.emissor", () -> EMISSOR);
        registry.add("rota-segura.core.jwt.jwks-uri", () -> CORE.baseUrl() + CAMINHO_JWKS);
    }

    @Autowired
    MockMvc mvc;

    @BeforeEach
    void publicarJwks() {
        CORE.stubFor(WireMock.get(urlPathEqualTo(CAMINHO_JWKS)).willReturn(okJson(jwks(CHAVE))));
    }

    @Test
    void tokenDoCoreValidoPassaPelaSeguranca() throws Exception {
        // Passou pela autenticação: a resposta é a do endpoint (o CORE de dados, nos testes, está fora do ar).
        mvc.perform(get("/api/v1/sistema/core").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(CHAVE)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.erro.codigo").value("fonte_indisponivel"));
    }

    @Test
    void perfilDaPonteValeNasRegrasPorPerfil() throws Exception {
        // Métricas são só de ADMIN: gestor_escolar (DIRETOR) não entra; admin_rede (ADMIN) entra.
        mvc.perform(get("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(CHAVE)))
                .andExpect(status().isForbidden());
        String admin = token(CHAVE, c -> c.claim("perfis", List.of("admin_rede")));
        mvc.perform(get("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isOk());
    }

    @Test
    void tokenComAssinaturaQueNaoConfereEhRecusado() throws Exception {
        mvc.perform(get("/api/v1/sistema/core")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(novaChave("core-1"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro.codigo").exists());
    }
}
