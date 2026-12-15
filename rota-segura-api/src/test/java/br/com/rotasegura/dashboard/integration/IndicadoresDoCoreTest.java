package br.com.rotasegura.dashboard.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.rotasegura.dashboard.integration.IndicadoresDoCore.Agrupar;
import br.com.rotasegura.shared.integration.core.CoreFalso;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** {@link IndicadoresDoCore} contra um CORE falso, com respostas no formato do OpenAPI. Dados fictícios. */
class IndicadoresDoCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private IndicadoresDoCore indicadores;

    @BeforeEach
    void montar() {
        indicadores = new IndicadoresDoCore(new CoreFalso(CORE.baseUrl()).cliente);
    }

    @Test
    void diaPorEscolaComOConsolidadoQuandoHouver() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/indicadores/dia")).willReturn(okJson("""
                {"data":{"dia":"2026-12-14","totais":[],"atualizado_em":"2026-12-14T08:00:00-03:00","escolas":[
                  {"escola":{"id":"3","nome":"Escola Fictícia Sol"},"matriculados":40,"chegaram_na_escola":30,
                   "embarcaram":28,"em_transito":2,"consolidado":{"presentes":29,"atrasos":1,"ausentes":10}},
                  {"escola":{"id":"4","nome":"Escola Fictícia Lua"},"matriculados":20,"chegaram_na_escola":0,
                   "embarcaram":0,"em_transito":0,"consolidado":null}]}}""")));

        var dia = indicadores.dia(LocalDate.of(2026, 12, 14), 3L).valor();

        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/indicadores/dia"))
                .withQueryParam("dia", equalTo("2026-12-14")).withQueryParam("escola_id", equalTo("3")));
        assertThat(dia.escolas()).hasSize(2);
        assertThat(dia.escolas().get(0).escola().id()).isEqualTo(3L);
        assertThat(dia.escolas().get(0).chegaramNaEscola()).isEqualTo(30);
        assertThat(dia.escolas().get(0).consolidado().atrasos()).isEqualTo(1);
        assertThat(dia.escolas().get(1).consolidado()).isNull();
    }

    @Test
    void frequenciaAgrupadaPorTurmaNoPeriodo() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/indicadores/frequencia")).willReturn(okJson("""
                {"data":[{"chave":31,"nome":"5º A","presentes":90,"atrasos":5,"ausentes":5,"saidas_antecipadas":0,
                          "total":100,"taxa_presenca":95.0}]}""")));

        var linhas = indicadores.frequencia(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 14), Agrupar.TURMA,
                null, 31L).valor();

        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/indicadores/frequencia"))
                .withQueryParam("inicio", equalTo("2026-12-01")).withQueryParam("fim", equalTo("2026-12-14"))
                .withQueryParam("agrupar", equalTo("turma")).withQueryParam("turma_id", equalTo("31")));
        assertThat(linhas).singleElement().satisfies(l -> {
            assertThat(l.chave()).isEqualTo("31");
            assertThat(l.total()).isEqualTo(100);
            assertThat(l.taxaPresenca()).isEqualByComparingTo(new BigDecimal("95.0"));
        });
    }
}
