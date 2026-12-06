package br.com.rotasegura.cadastros;

import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.CAMINHO_JWKS;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.EMISSOR;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.jwks;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.novaChave;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.token;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.rotasegura.BancoDeTeste;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.nimbusds.jose.jwk.RSAKey;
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

/** Repasse das telas de cadastro ao CORE, com um CORE falso. Dados fictícios. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BancoDeTeste.class)
class CadastrosNoCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final RSAKey CHAVE = novaChave("core-1");

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry registry) {
        registry.add("rota-segura.core.base-url", CORE::baseUrl);
        registry.add("rota-segura.core.jwt.emissor", () -> EMISSOR);
        registry.add("rota-segura.core.jwt.jwks-uri", () -> CORE.baseUrl() + CAMINHO_JWKS);
    }

    @Autowired
    MockMvc mvc;

    private String acesso;

    @BeforeEach
    void core() {
        CORE.stubFor(WireMock.get(urlPathEqualTo(CAMINHO_JWKS)).willReturn(okJson(jwks(CHAVE))));
        acesso = "Bearer " + token(CHAVE);
    }

    @Test
    void listaComOTokenDoUsuarioERepassaAConsulta() throws Exception {
        CORE.stubFor(WireMock.get(urlPathEqualTo("/usuarios"))
                .willReturn(okJson("{\"data\":[{\"id\":7,\"nome\":\"Pessoa Fictícia\"}],\"meta\":{\"page\":2}}")));

        mvc.perform(get("/api/v1/core/usuarios?busca=pessoa&page=2").header(HttpHeaders.AUTHORIZATION, acesso))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].nome").value("Pessoa Fictícia"))
                .andExpect(jsonPath("$.meta.page").value(2));

        CORE.verify(WireMock.getRequestedFor(urlPathEqualTo("/usuarios"))
                .withQueryParam("busca", equalTo("pessoa"))
                .withQueryParam("page", equalTo("2"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo(acesso)));
    }

    @Test
    void escritaLevaOCorpoEDevolveOStatusDoCore() throws Exception {
        CORE.stubFor(WireMock.post(urlPathEqualTo("/usuarios"))
                .willReturn(aResponse().withStatus(201).withHeader("Content-Type", "application/json")
                        .withBody("{\"data\":{\"id\":8}}")));
        String corpo = "{\"nome\":\"Pessoa Fictícia\",\"email\":\"pessoa@escola.invalid\",\"perfis\":[{\"perfil\":\"secretaria\"}]}";

        mvc.perform(post("/api/v1/core/usuarios").header(HttpHeaders.AUTHORIZATION, acesso)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(8));

        CORE.verify(WireMock.postRequestedFor(urlPathEqualTo("/usuarios")).withRequestBody(equalToJson(corpo)));
    }

    @Test
    void erroDoCoreVoltaComoVeio() throws Exception {
        CORE.stubFor(WireMock.patch(urlPathEqualTo("/usuarios/7")).willReturn(aResponse().withStatus(422)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"erro\":{\"codigo\":\"validacao\",\"mensagem\":\"Há campos inválidos.\","
                        + "\"campos\":{\"email\":[\"Já existe.\"]}}}")));

        mvc.perform(patch("/api/v1/core/usuarios/7").header(HttpHeaders.AUTHORIZATION, acesso)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"repetido@escola.invalid\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.erro.campos.email[0]").value("Já existe."));
    }

    @Test
    void falhaInternaDoCoreViraFonteIndisponivelSemExporOCorpo() throws Exception {
        CORE.stubFor(WireMock.get(urlPathEqualTo("/escolas")).willReturn(aResponse().withStatus(500)
                .withBody("stack trace interno")));

        mvc.perform(get("/api/v1/core/escolas").header(HttpHeaders.AUTHORIZATION, acesso))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.erro.codigo").value("fonte_indisponivel"));
    }

    @Test
    void recursoForaDaListaOuCaminhoEstranhoNaoSaiDoPainel() throws Exception {
        for (String url : new String[] {"/api/v1/core/auth/sair", "/api/v1/core/situacao",
                "/api/v1/core/usuarios/7%2F..%2Fauth", "/api/v1/core/USUARIOS"}) {
            mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, acesso))
                    .andExpect(result -> {
                        int s = result.getResponse().getStatus();
                        if (s != 404 && s != 400) {
                            throw new AssertionError(url + " deveria ser recusada, veio " + s);
                        }
                    });
        }
        CORE.verify(exactly(0), anyRequestedFor(anyUrl()).withHeader(HttpHeaders.AUTHORIZATION, equalTo(acesso)));
    }

    @Test
    void fotoEmMultipartChegaIntactaAoCore() throws Exception {
        CORE.stubFor(WireMock.post(urlPathEqualTo("/alunos/9/foto")).willReturn(okJson("{\"data\":{\"id\":9}}")));
        String tipo = "multipart/form-data; boundary=limite-ficticio";
        String corpo = "--limite-ficticio\r\nContent-Disposition: form-data; name=\"foto\"; filename=\"f.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\nbytes-ficticios\r\n--limite-ficticio--\r\n";

        mvc.perform(post("/api/v1/core/alunos/9/foto").header(HttpHeaders.AUTHORIZATION, acesso)
                        .contentType(tipo).content(corpo))
                .andExpect(status().isOk());

        CORE.verify(WireMock.postRequestedFor(urlPathEqualTo("/alunos/9/foto"))
                .withHeader(HttpHeaders.CONTENT_TYPE, containing("boundary=limite-ficticio"))
                .withRequestBody(equalTo(corpo)));
    }

    @Test
    void corpoAcimaDoLimiteNaoSaiDoPainel() throws Exception {
        mvc.perform(post("/api/v1/core/alunos/9/foto").header(HttpHeaders.AUTHORIZATION, acesso)
                        .contentType("multipart/form-data; boundary=x").content(new byte[5 * 1024 * 1024 + 1]))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.erro.codigo").value("corpo_grande"));
        CORE.verify(exactly(0), WireMock.postRequestedFor(urlPathEqualTo("/alunos/9/foto")));
    }

    @Test
    void tokenDoLoginAntigoNaoChegaAoCore() throws Exception {
        mvc.perform(get("/api/v1/core/usuarios").with(jwt().jwt(j -> j.issuer("rota-segura").subject("1")
                        .claim("perfil", "ADMIN"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro.codigo").value("login_core_necessario"));
    }

    @Test
    void semTokenNemChega() throws Exception {
        mvc.perform(get("/api/v1/core/usuarios")).andExpect(status().isUnauthorized());
    }
}
