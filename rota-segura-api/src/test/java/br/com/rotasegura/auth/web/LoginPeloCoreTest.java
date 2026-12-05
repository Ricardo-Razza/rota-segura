package br.com.rotasegura.auth.web;

import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.CAMINHO_JWKS;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.EMISSOR;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.jwks;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.novaChave;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.token;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.rotasegura.BancoDeTeste;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.nimbusds.jose.jwk.RSAKey;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Login, renovação, saída e /me pelo CORE através do BFF, com um CORE falso (WireMock). Dados fictícios. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTeste.class)
class LoginPeloCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final RSAKey CHAVE = novaChave("core-1");
    private static final String LOGIN = "{\"login\":\"gestora@escola.invalid\",\"senha\":\"senha-ficticia\"}";

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry registry) {
        registry.add("rota-segura.core.base-url", CORE::baseUrl);
        registry.add("rota-segura.core.jwt.emissor", () -> EMISSOR);
        registry.add("rota-segura.core.jwt.jwks-uri", () -> CORE.baseUrl() + CAMINHO_JWKS);
    }

    @Autowired
    MockMvc mvc;

    @BeforeEach
    void core() {
        CORE.stubFor(WireMock.get(urlPathEqualTo(CAMINHO_JWKS)).willReturn(okJson(jwks(CHAVE))));
        CORE.stubFor(WireMock.get(urlPathEqualTo("/me"))
                .willReturn(okJson("{\"data\":{\"id\":42,\"nome\":\"Gestora Fictícia\"}}")));
    }

    private static String sessao(String refresh) {
        return "{\"data\":{\"token_acesso\":\"" + token(CHAVE) + "\",\"tipo_token\":\"Bearer\",\"expira_em_segundos\":900,"
                + "\"refresh_token\":\"" + refresh + "\"}}";
    }

    @Test
    void loginPeloCoreDevolveTokenUsuarioEGuardaORefreshNoCookie() throws Exception {
        CORE.stubFor(post(urlPathEqualTo("/auth/entrar")).willReturn(okJson(sessao("refresh-1"))));

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiraEmSegundos").value(900))
                .andExpect(jsonPath("$.usuario.id").value(42))
                .andExpect(jsonPath("$.usuario.nome").value("Gestora Fictícia"))
                .andExpect(jsonPath("$.usuario.perfil").value("DIRETOR"))
                .andExpect(jsonPath("$.usuario.escolas[0]").value(3))
                .andExpect(jsonPath("$.usuario.permissoes").value(org.hamcrest.Matchers.contains("alunos.ver", "frequencia.ver")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("rs_refresh=refresh-1")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")));

        // O refresh precisa vir no corpo: cliente=aplicativo.
        CORE.verify(postRequestedFor(urlPathEqualTo("/auth/entrar")).withRequestBody(equalToJson(
                "{\"email\":\"gestora@escola.invalid\",\"senha\":\"senha-ficticia\",\"cliente\":\"aplicativo\"}")));
    }

    @Test
    void credencialRecusadaPeloCoreViraCredenciaisInvalidas() throws Exception {
        CORE.stubFor(post(urlPathEqualTo("/auth/entrar")).willReturn(aResponse().withStatus(422)
                .withHeader("Content-Type", "application/json").withBody("{\"message\":\"inválido\"}")));

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro.codigo").value("credenciais_invalidas"));
    }

    @Test
    void renovaComORefreshDoCookieETrocaOCookie() throws Exception {
        CORE.stubFor(post(urlPathEqualTo("/auth/renovar")).withRequestBody(equalToJson("{\"refresh_token\":\"refresh-1\"}"))
                .willReturn(okJson(sessao("refresh-2"))));

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/refresh").cookie(new Cookie("rs_refresh", "refresh-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("rs_refresh=refresh-2")));
    }

    @Test
    void refreshRecusadoOuReutilizadoMandaParaOLogin() throws Exception {
        CORE.stubFor(post(urlPathEqualTo("/auth/renovar")).willReturn(aResponse().withStatus(401)));

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/refresh").cookie(new Cookie("rs_refresh", "refresh-usado")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro.codigo").value("sessao_expirada"));
    }

    @Test
    void sairEncerraASessaoNoCoreEApagaOCookie() throws Exception {
        CORE.stubFor(post(urlPathEqualTo("/auth/sair")).willReturn(okJson("{}")));

        mvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/logout").cookie(new Cookie("rs_refresh", "refresh-1")))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        CORE.verify(postRequestedFor(urlPathEqualTo("/auth/sair"))
                .withRequestBody(equalToJson("{\"refresh_token\":\"refresh-1\"}")));
    }

    @Test
    void meComTokenDoCoreTrazONomeDoCore() throws Exception {
        String acesso = token(CHAVE);

        mvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + acesso))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Gestora Fictícia"))
                .andExpect(jsonPath("$.perfil").value("DIRETOR"))
                .andExpect(jsonPath("$.veiculos").isEmpty())
                .andExpect(jsonPath("$.permissoes[1]").value("frequencia.ver"));

        CORE.verify(WireMock.getRequestedFor(urlPathEqualTo("/me"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer " + acesso)));
    }
}
