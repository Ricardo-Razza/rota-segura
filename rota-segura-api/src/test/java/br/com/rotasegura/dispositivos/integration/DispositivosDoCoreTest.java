package br.com.rotasegura.dispositivos.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.rotasegura.shared.integration.core.CoreFalso;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** {@link DispositivosDoCore} contra um CORE falso. Todos os dados são fictícios. */
class DispositivosDoCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private CoreFalso core;
    private DispositivosDoCore dispositivos;

    @BeforeEach
    void montar() {
        core = new CoreFalso(CORE.baseUrl());
        dispositivos = new DispositivosDoCore(core.cliente, core.dominios);
        CORE.stubFor(get(urlPathEqualTo("/api/v1/leitores")).willReturn(okJson("""
                {"data":[
                  {"id":5,"descricao":"Leitor do ônibus","tipo":"veicular","escola":null,"veiculo_id":7,
                   "id_isup":"X1","mac":"00:00:00:00:00:05","alunos":{"vinculados":0}},
                  {"id":9,"descricao":"Leitor da portaria","tipo":"escolar","escola":{"id":3,"nome":"Escola Fictícia"},
                   "veiculo_id":null,"mac":"00:00:00:00:00:09"},
                  {"id":11,"descricao":"Leitor novo","tipo":"portatil","escola":null,"veiculo_id":null}
                ],"meta":{"page":1,"per_page":100,"total":3}}""")));
    }

    private static void stubComplementos() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas")).willReturn(okJson("""
                {"data":[{"id":3,"nome":"Escola Fictícia","latitude":-29.9,"longitude":-50.1}],
                 "meta":{"page":1,"per_page":100,"total":1}}""")));
        CORE.stubFor(get(urlPathEqualTo("/api/v1/veiculos")).willReturn(okJson("""
                {"data":[{"id":7,"prefixo":"V-07","rastreador":"TR-7","ativo":true}],
                 "meta":{"page":1,"per_page":100,"total":1}}""")));
    }

    @Test
    void leitoresViramOFormatoDoPainelComEscolaEVeiculo() {
        stubComplementos();

        var leitores = dispositivos.listarTodos().valor().itens();

        assertThat(leitores).extracting(DispositivoFacialDto::id).containsExactly("5", "9");
        DispositivoFacialDto onibus = leitores.get(0);
        assertThat(onibus.tipoDeUsoDispositivoId()).isEqualTo("veicular");
        assertThat(onibus.veiculoId()).isEqualTo("7");
        assertThat(onibus.veiculoPrefixo()).isEqualTo("V-07");
        assertThat(onibus.veiculoIdentificadorRastreador()).isEqualTo("TR-7");
        assertThat(onibus.escolaId()).isNull();
        DispositivoFacialDto portaria = leitores.get(1);
        assertThat(portaria.tipoDeUsoDispositivoId()).isEqualTo("escolar");
        assertThat(portaria.tipoDeUsoDispositivoDescricao()).isEqualTo("Escolar");
        assertThat(portaria.escolaId()).isEqualTo("3");
        assertThat(portaria.escolaLatitude()).isEqualTo("-29.9");
        assertThat(portaria.escolaLongitude()).isEqualTo("-50.1");
    }

    @Test
    void tipoDesconhecidoIgnoraOLeitorEViraPendencia() {
        stubComplementos();

        dispositivos.listarTodos();

        assertThat(core.pendencias.vistasNosUltimos(Duration.ofHours(1)))
                .singleElement().satisfies(p -> {
                    assertThat(p.dominio()).isEqualTo("leitor.tipo");
                    assertThat(p.valor()).isEqualTo("portatil");
                });
    }

    @Test
    void semEscolasEVeiculosOLeitorSegueSemOsComplementos() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas")).willReturn(serverError()));
        CORE.stubFor(get(urlPathEqualTo("/api/v1/veiculos")).willReturn(serverError()));

        var leitores = dispositivos.listarTodos().valor().itens();

        assertThat(leitores).hasSize(2);
        assertThat(leitores.get(1).escolaId()).isEqualTo("3");
        assertThat(leitores.get(1).escolaLatitude()).isNull();
        assertThat(leitores.get(0).veiculoPrefixo()).isNull();
    }
}
