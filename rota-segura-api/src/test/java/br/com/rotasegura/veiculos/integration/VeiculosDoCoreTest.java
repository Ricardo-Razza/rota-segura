package br.com.rotasegura.veiculos.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import br.com.rotasegura.shared.integration.core.CoreFalso;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** {@link VeiculosDoCore} contra um CORE falso. Todos os dados são fictícios. */
class VeiculosDoCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private VeiculosDoCore veiculos;

    @BeforeEach
    void montar() {
        veiculos = new VeiculosDoCore(new CoreFalso(CORE.baseUrl()).cliente);
    }

    private static void stubFrota() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/veiculos")).willReturn(okJson("""
                {"data":[
                  {"id":7,"prefixo":"V-07","placa":"AAA0A00","marca":"Marca","modelo":"Modelo","cor":"Amarelo",
                   "capacidade":40,"rastreador":"TR-7","ativo":true,"leitores":[]},
                  {"id":8,"prefixo":"V-08","placa":"BBB0B00","ativo":false,"leitores":[]}
                ],"meta":{"page":1,"per_page":100,"total":2}}""")));
    }

    @Test
    void frotaViraOFormatoDoPainelSemOsInativos() {
        stubFrota();

        var frota = veiculos.listarTodos().valor().itens();

        assertThat(frota).singleElement().satisfies(v -> {
            assertThat(v.id()).isEqualTo("7");
            assertThat(v.prefixo()).isEqualTo("V-07");
            assertThat(v.placa()).isEqualTo("AAA0A00");
            assertThat(v.identificadorRastreador()).isEqualTo("TR-7");
            assertThat(v.imagem()).isNull();
        });
    }

    @Test
    void posicaoViraALocalizacaoNoFormatoTraccarComACapacidadeDoCadastro() {
        stubFrota();
        CORE.stubFor(get(urlPathEqualTo("/api/v1/veiculos/7/posicao")).willReturn(okJson("""
                {"data":{"veiculo":{"id":7,"prefixo":"V-07","placa":"AAA0A00"},"situacao":"em_movimento",
                 "rastreador":{"status":"online","ultima_comunicacao":"2026-12-05T10:00:05-03:00"},
                 "posicao":{"latitude":-29.97,"longitude":-50.13,"data_hora":"2026-12-05T10:00:00-03:00",
                  "velocidade_kmh":37.04,"direcao_graus":90,"em_movimento":true,"ignicao":null,"valida":true}}}""")));

        DadosVeiculoDto dados = veiculos.dados(7);

        var l = dados.localizacao();
        assertThat(l.latitude()).isEqualTo(-29.97);
        assertThat(l.longitude()).isEqualTo(-50.13);
        // O painel lê a velocidade em nós (formato Traccar da PoC): 37,04 km/h = 20 nós.
        assertThat(l.speed()).isCloseTo(20.0, within(0.001));
        assertThat(l.course()).isEqualTo(90.0);
        assertThat(l.fixTime()).isEqualTo("2026-12-05T10:00:00-03:00");
        assertThat(l.valid()).isTrue();
        assertThat(l.attributes().motion()).isTrue();
        assertThat(dados.capacidadeInformada()).isEqualTo(40);
    }

    @Test
    void semPosicaoNoCoreFicaSemLocalizacao() {
        stubFrota();
        CORE.stubFor(get(urlPathEqualTo("/api/v1/veiculos/7/posicao")).willReturn(okJson("""
                {"data":{"veiculo":{"id":7},"situacao":"sem_rastreador","rastreador":null,"posicao":null}}""")));

        assertThat(veiculos.dados(7).localizacao()).isNull();
    }

    @Test
    void posicaoSegueSemACapacidadeSeOCadastroFalhar() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/veiculos")).willReturn(serverError()));
        CORE.stubFor(get(urlPathEqualTo("/api/v1/veiculos/7/posicao")).willReturn(okJson("""
                {"data":{"situacao":"parado","posicao":{"latitude":-29.97,"longitude":-50.13,
                 "data_hora":"2026-12-05T10:00:00-03:00","valida":true}}}""")));

        DadosVeiculoDto dados = veiculos.dados(7);

        assertThat(dados.localizacao()).isNotNull();
        assertThat(dados.localizacao().speed()).isNull();
        assertThat(dados.capacidadeInformada()).isZero();
    }
}
