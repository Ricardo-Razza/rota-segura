package br.com.rotasegura.shared.integration.core;

import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.rotasegura.shared.erro.AcessoNegadoException;
import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
import br.com.rotasegura.shared.erro.ConflitoException;
import br.com.rotasegura.shared.erro.LimiteDeRequisicoesException;
import br.com.rotasegura.shared.erro.NaoAutenticadoException;
import br.com.rotasegura.shared.erro.RecursoNaoEncontradoException;
import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import br.com.rotasegura.shared.integration.CacheProperties;
import br.com.rotasegura.shared.integration.ChamadaResiliente;
import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/** {@link ClienteCore} contra um CORE falso (WireMock). Todos os dados e tokens são fictícios. */
class ClienteCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private static final ParameterizedTypeReference<PaginaCore<EscolaFicticia>> PAGINA_ESCOLAS =
            new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<ClienteCore.Envelope<EscolaFicticia>> ESCOLA =
            new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<ClienteCore.Envelope<SituacaoFicticia>> SITUACAO =
            new ParameterizedTypeReference<>() { };

    private static final String ERRO_401 = """
            {"erro":{"codigo":"nao_autenticado","mensagem":"Faça login para continuar."}}""";

    record EscolaFicticia(long id, String nome) {
    }

    record SituacaoFicticia(String sistema, String versao, String ambiente, String dataHora) {
    }

    /** Token da "requisição atual", trocado pelos testes para simular usuários diferentes. */
    private final AtomicReference<TokenCore> tokenAtual =
            new AtomicReference<>(new TokenCore("token-ficticio-a", "usuario-a"));

    private ChamadaResiliente chamada;
    private ClienteCore cliente;

    @BeforeEach
    void montar() {
        cliente = novoCliente(200);
    }

    @AfterEach
    void desmontar() {
        chamada.limparTudo();
    }

    private ClienteCore novoCliente(int maxPaginas) {
        return novoCliente(maxPaginas, tokenAtual::get);
    }

    private ClienteCore novoCliente(int maxPaginas, FornecedorDeTokenCore tokens) {
        var props = new ClienteCoreProperties(CORE.baseUrl() + "/api/v1", null,
                Duration.ofSeconds(1), Duration.ofMillis(500), maxPaginas, 2);
        // Mesmas regras do application.yml: retry e falha do circuito só em 5xx e erro de conexão.
        var retries = RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(10))
                .retryExceptions(HttpServerErrorException.class, ResourceAccessException.class)
                .build());
        var circuitos = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .recordExceptions(HttpServerErrorException.class, ResourceAccessException.class)
                .build());
        var cache = new CacheProperties(Duration.ofMinutes(10), Duration.ofSeconds(30), Duration.ofHours(24),
                Duration.ofMinutes(30));
        chamada = new ChamadaResiliente(circuitos, retries, cache, Clock.systemUTC(), new SimpleMeterRegistry());
        RestClient restClient = new ClienteCoreConfig().coreRestClient(RestClient.builder(), props, new com.fasterxml.jackson.databind.ObjectMapper());
        return new ClienteCore(restClient, chamada, tokens, props);
    }

    private static void stubPaginaEscolas(int pagina, int total, String... nomes) {
        StringBuilder data = new StringBuilder();
        for (int i = 0; i < nomes.length; i++) {
            if (i > 0) {
                data.append(',');
            }
            data.append("{\"id\":").append(pagina * 10 + i).append(",\"nome\":\"").append(nomes[i]).append("\"}");
        }
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas"))
                .withQueryParam("page", equalTo(String.valueOf(pagina)))
                .willReturn(okJson("{\"data\":[" + data + "],\"meta\":{\"page\":" + pagina
                        + ",\"per_page\":2,\"total\":" + total + "}}")));
    }

    @Test
    void buscaPorIdRepassandoOBearerEDesembrulhandoOData() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7"))
                .willReturn(okJson("{\"data\":{\"id\":7,\"nome\":\"ESCOLA FICTICIA SETE\"}}")));

        ResultadoCache<EscolaFicticia> resultado = cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA);

        assertThat(resultado.desatualizado()).isFalse();
        assertThat(resultado.valor()).isEqualTo(new EscolaFicticia(7, "ESCOLA FICTICIA SETE"));
        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/escolas/7"))
                .withHeader("Authorization", equalTo("Bearer token-ficticio-a"))
                .withHeader("Accept", equalTo("application/json")));
    }

    @Test
    void percorreAsPaginasPeloTotalDoMetaEUsaCacheNaSegundaChamada() {
        stubPaginaEscolas(1, 5, "ESCOLA A", "ESCOLA B");
        stubPaginaEscolas(2, 5, "ESCOLA C", "ESCOLA D");
        stubPaginaEscolas(3, 5, "ESCOLA E");

        ColecaoPaginada<EscolaFicticia> todas = cliente.todas(RecursoCore.ESCOLAS, "/escolas", PAGINA_ESCOLAS).valor();

        assertThat(todas.itens()).extracting(EscolaFicticia::nome)
                .containsExactly("ESCOLA A", "ESCOLA B", "ESCOLA C", "ESCOLA D", "ESCOLA E");
        assertThat(todas.paginasLidas()).isEqualTo(3);
        assertThat(todas.truncada()).isFalse();
        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/escolas"))
                .withQueryParam("page", equalTo("2"))
                .withQueryParam("per_page", equalTo("2")));

        cliente.todas(RecursoCore.ESCOLAS, "/escolas", PAGINA_ESCOLAS);
        CORE.verify(3, getRequestedFor(urlPathEqualTo("/api/v1/escolas")));
    }

    @Test
    void paraNoLimiteDePaginasEMarcaComoTruncada() {
        cliente = novoCliente(2);
        stubPaginaEscolas(1, 9, "ESCOLA A", "ESCOLA B");
        stubPaginaEscolas(2, 9, "ESCOLA C", "ESCOLA D");

        ColecaoPaginada<EscolaFicticia> todas = cliente.todas(RecursoCore.ESCOLAS, "/escolas", PAGINA_ESCOLAS).valor();

        assertThat(todas.itens()).hasSize(4);
        assertThat(todas.paginasLidas()).isEqualTo(2);
        assertThat(todas.truncada()).isTrue();
    }

    @Test
    void devolveUmaPaginaSo() {
        stubPaginaEscolas(2, 5, "ESCOLA C", "ESCOLA D");

        PaginaCore<EscolaFicticia> pagina = cliente.pagina(RecursoCore.ESCOLAS, "/escolas", 2, PAGINA_ESCOLAS).valor();

        assertThat(pagina.data()).extracting(EscolaFicticia::nome).containsExactly("ESCOLA C", "ESCOLA D");
        assertThat(pagina.meta().ultimaPagina()).isEqualTo(3);
        assertThat(pagina.temProxima()).isTrue();
    }

    private static void stubErro(int status, String corpo) {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7")).willReturn(aResponse().withStatus(status)
                .withHeader("Content-Type", "application/json").withBody(corpo)));
    }

    @Test
    void erro401ComTokenDoUsuarioPedeNovoLoginSemRetry() {
        stubErro(401, ERRO_401);

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOfSatisfying(NaoAutenticadoException.class, e -> {
                    assertThat(e.getCodigo()).isEqualTo("nao_autenticado");
                    assertThat(e.getMessage()).isEqualTo("Faça login para continuar.");
                });
        CORE.verify(1, getRequestedFor(urlPathEqualTo("/api/v1/escolas/7")));
    }

    @Test
    void erro401ComTokenDeServicoViraFonteIndisponivelENaoDerrubaASessao() {
        tokenAtual.set(new TokenCore("token-de-servico-ficticio", "servico", true));
        stubErro(401, ERRO_401);

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOf(ApiExternaIndisponivelException.class);
        CORE.verify(1, getRequestedFor(urlPathEqualTo("/api/v1/escolas/7")));
    }

    @Test
    void erro403ViraAcessoNegadoComOCodigoDoCore() {
        stubErro(403, "{\"erro\":{\"codigo\":\"sem_permissao\",\"mensagem\":\"Sem permissão para esta escola.\"}}");

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOfSatisfying(AcessoNegadoException.class, e -> {
                    assertThat(e.getCodigo()).isEqualTo("sem_permissao");
                    assertThat(e.getMessage()).isEqualTo("Sem permissão para esta escola.");
                });
    }

    @Test
    void erro404ViraRecursoNaoEncontradoComOCodigoDoCore() {
        stubErro(404, "{\"erro\":{\"codigo\":\"nao_encontrado\",\"mensagem\":\"Não encontrado.\"}}");

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOfSatisfying(RecursoNaoEncontradoException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("nao_encontrado"));
    }

    @Test
    void erro409ViraConflito() {
        stubErro(409, "{\"erro\":{\"codigo\":\"matricula_ativa\",\"mensagem\":\"Já existe matrícula ativa.\"}}");

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOfSatisfying(ConflitoException.class,
                        e -> assertThat(e.getCodigo()).isEqualTo("matricula_ativa"));
    }

    @Test
    void erro422LevaOsCamposDoContrato() {
        stubErro(422, """
                {"erro":{"codigo":"validacao","mensagem":"Há campos inválidos.",
                 "campos":{"nome":["O nome é obrigatório."],"inep":"O INEP deve ter 8 dígitos."}}}""");

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOfSatisfying(RequisicaoInvalidaException.class, e -> {
                    assertThat(e.isValidacao()).isTrue();
                    assertThat(e.getCodigo()).isEqualTo("validacao");
                    assertThat(e.getCampos()).containsEntry("nome", List.of("O nome é obrigatório."))
                            .containsEntry("inep", List.of("O INEP deve ter 8 dígitos."));
                });
    }

    @Test
    void erro422NoFormatoDoLaravelTambemEhLido() {
        stubErro(422, "{\"message\":\"Dados inválidos.\",\"errors\":{\"nome\":[\"O nome é obrigatório.\"]}}");

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOfSatisfying(RequisicaoInvalidaException.class, e -> {
                    assertThat(e.getMessage()).isEqualTo("Dados inválidos.");
                    assertThat(e.getCodigo()).isNull();
                    assertThat(e.getCampos()).containsEntry("nome", List.of("O nome é obrigatório."));
                });
    }

    @Test
    void erro429RepassaORetryAfterSemNovaTentativa() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7")).willReturn(aResponse().withStatus(429)
                .withHeader("Content-Type", "application/json").withHeader("Retry-After", "30")
                .withBody("{\"erro\":{\"codigo\":\"muitas_requisicoes\",\"mensagem\":\"Aguarde.\"}}")));

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOfSatisfying(LimiteDeRequisicoesException.class, e -> {
                    assertThat(e.getAguardar()).isEqualTo(Duration.ofSeconds(30));
                    assertThat(e.getCodigo()).isEqualTo("muitas_requisicoes");
                });
        CORE.verify(1, getRequestedFor(urlPathEqualTo("/api/v1/escolas/7")));
    }

    @Test
    void erroSemCorpoUsaMensagemPadrao() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7")).willReturn(aResponse().withStatus(403)));

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOfSatisfying(AcessoNegadoException.class, e -> {
                    assertThat(e.getMessage()).isEqualTo("Você não tem permissão para esta operação.");
                    assertThat(e.getCodigo()).isNull();
                });
    }

    @Test
    void erroNaListaPaginadaTambemETraduzido() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas")).willReturn(aResponse().withStatus(403)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"erro\":{\"codigo\":\"sem_permissao\",\"mensagem\":\"Sem permissão.\"}}")));

        assertThatThrownBy(() -> cliente.todas(RecursoCore.ESCOLAS, "/escolas", PAGINA_ESCOLAS))
                .isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void repeteAChamadaQuandoOCoreDevolve500() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7")).inScenario("instavel")
                .whenScenarioStateIs(Scenario.STARTED).willReturn(serverError()).willSetStateTo("voltou"));
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7")).inScenario("instavel")
                .whenScenarioStateIs("voltou")
                .willReturn(okJson("{\"data\":{\"id\":7,\"nome\":\"ESCOLA FICTICIA SETE\"}}")));

        var resultado = cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA);

        assertThat(resultado.valor().nome()).isEqualTo("ESCOLA FICTICIA SETE");
        CORE.verify(2, getRequestedFor(urlPathEqualTo("/api/v1/escolas/7")));
    }

    @Test
    void com5xxServeOUltimoValorBomComoDesatualizado() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7"))
                .willReturn(okJson("{\"data\":{\"id\":7,\"nome\":\"ESCOLA FICTICIA SETE\"}}")));
        cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA);

        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7")).willReturn(serverError()));
        chamada.invalidarRecentes(); // simula o vencimento do TTL

        var resultado = cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA);

        assertThat(resultado.desatualizado()).isTrue();
        assertThat(resultado.valor().nome()).isEqualTo("ESCOLA FICTICIA SETE");
    }

    @Test
    void com5xxESemValorAnteriorAvisaQueOCoreEstaIndisponivel() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7")).willReturn(serverError()));

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOf(ApiExternaIndisponivelException.class);
        CORE.verify(3, getRequestedFor(urlPathEqualTo("/api/v1/escolas/7")));
    }

    @Test
    void cacheSeparadoPorUsuario() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7"))
                .withHeader("Authorization", equalTo("Bearer token-ficticio-a"))
                .willReturn(okJson("{\"data\":{\"id\":7,\"nome\":\"VISTA DO USUARIO A\"}}")));
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/7"))
                .withHeader("Authorization", equalTo("Bearer token-ficticio-b"))
                .willReturn(okJson("{\"data\":{\"id\":7,\"nome\":\"VISTA DO USUARIO B\"}}")));

        var deA = cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA).valor();
        tokenAtual.set(new TokenCore("token-ficticio-b", "usuario-b"));
        var deB = cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA).valor();
        tokenAtual.set(new TokenCore("token-ficticio-a", "usuario-a"));
        var deANovamente = cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA).valor();

        assertThat(deA.nome()).isEqualTo("VISTA DO USUARIO A");
        assertThat(deB.nome()).isEqualTo("VISTA DO USUARIO B");
        assertThat(deANovamente.nome()).isEqualTo("VISTA DO USUARIO A");
        CORE.verify(2, getRequestedFor(urlPathEqualTo("/api/v1/escolas/7")));
    }

    @Test
    void rotaPublicaNaoEnviaToken() {
        tokenAtual.set(null); // nem precisa haver token
        CORE.stubFor(get(urlPathEqualTo("/api/v1/situacao")).willReturn(okJson("""
                {"data":{"sistema":"CORE FICTICIO","versao":"0.0.0-teste","ambiente":"teste",
                 "data_hora":"2026-12-05T08:00:00-03:00"}}""")));

        var situacao = cliente.publica(RecursoCore.SITUACAO, "/situacao", SITUACAO).valor();

        assertThat(situacao.sistema()).isEqualTo("CORE FICTICIO");
        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/situacao")).withHeader("Authorization", absent()));
    }

    @Test
    void semTokenNaoChamaOCore() {
        var semToken = new TokenDeServicoCore(new ClienteCoreProperties(CORE.baseUrl(), "  ",
                Duration.ofSeconds(1), Duration.ofMillis(500), 10, 2));
        cliente = novoCliente(10, semToken);

        assertThatThrownBy(() -> cliente.porId(RecursoCore.ESCOLAS, "/escolas", 7, ESCOLA))
                .isInstanceOf(CoreSemTokenException.class)
                .hasMessageContaining("ROTA_CORE_TOKEN");
        CORE.verify(0, anyRequestedFor(anyUrl()));
    }
}
