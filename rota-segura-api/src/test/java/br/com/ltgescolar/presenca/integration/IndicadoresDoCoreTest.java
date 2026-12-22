package br.com.ltgescolar.presenca.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.ltgescolar.presenca.integration.IndicadoresDoCore.Agrupar;
import br.com.ltgescolar.shared.integration.core.CoreFalso;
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

    @Test
    void frequenciaDoAlunoPeloCaminhoDoAlunoComAsDatas() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/alunos/7/frequencia")).willReturn(okJson("""
                {"data":[{"data":"2026-12-14","marca":"atraso","entrada_em":"2026-12-14T07:42:00-03:00","atraso_min":12},
                         {"data":"2026-12-15","marca":null,"entrada_em":null,"atraso_min":null}]}""")));

        var dias = indicadores.doAluno(7, LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 15)).valor();

        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/alunos/7/frequencia"))
                .withQueryParam("inicio", equalTo("2026-12-14")).withQueryParam("fim", equalTo("2026-12-15")));
        assertThat(dias).hasSize(2);
        assertThat(dias.get(0).marca()).isEqualTo("atraso");
        assertThat(dias.get(0).atrasoMin()).isEqualTo(12L);
        assertThat(dias.get(0).entradaEm()).isEqualTo("2026-12-14T07:42:00-03:00");
        assertThat(dias.get(1).marca()).isNull();
    }

    @Test
    void ausentesDoDiaLeTodasAsPaginasMantendoOsFiltros() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/frequencia")).withQueryParam("page", equalTo("1")).willReturn(okJson("""
                {"data":[{"id":1,"aluno":{"id":7,"nome":"Aluno Fictício"},"escola_id":3,"situacao":"ausente"}],
                 "meta":{"page":1,"per_page":1,"total":2}}""")));
        CORE.stubFor(get(urlPathEqualTo("/api/v1/frequencia")).withQueryParam("page", equalTo("2")).willReturn(okJson("""
                {"data":[{"id":2,"aluno":{"id":8,"nome":"Aluna Fictícia"},"escola_id":3,"situacao":"ausente"}],
                 "meta":{"page":2,"per_page":1,"total":2}}""")));

        var linhas = indicadores.ausentes(LocalDate.of(2026, 12, 15), 3L, 31L).valor();

        CORE.verify(2, getRequestedFor(urlPathEqualTo("/api/v1/frequencia"))
                .withQueryParam("inicio", equalTo("2026-12-15")).withQueryParam("fim", equalTo("2026-12-15"))
                .withQueryParam("situacao", equalTo("ausente")).withQueryParam("escola_id", equalTo("3"))
                .withQueryParam("turma_id", equalTo("31")));
        assertThat(linhas.itens()).extracting(p -> p.aluno().id()).containsExactly(7L, 8L);
        assertThat(linhas.itens().get(0).toString()).as("sem nome em log").doesNotContain("Fictício");
    }

    @Test
    void linhasDoPeriodoTrazemDiaESituacaoComOsFiltros() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/frequencia")).willReturn(okJson("""
                {"data":[{"id":"5","aluno":{"id":"7","nome":"Aluno Fictício"},"escola_id":"3","turma_id":"31",
                          "dia":"2026-12-14","situacao":"atraso","minutos_atraso":"12"}],
                 "meta":{"page":1,"per_page":100,"total":1}}""")));

        var linhas = indicadores.doPeriodo(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 14), 3L, 31L).valor();

        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/frequencia"))
                .withQueryParam("inicio", equalTo("2026-12-01")).withQueryParam("fim", equalTo("2026-12-14"))
                .withQueryParam("escola_id", equalTo("3")).withQueryParam("turma_id", equalTo("31"))
                .withoutQueryParam("situacao"));
        assertThat(linhas.itens()).singleElement().satisfies(p -> {
            assertThat(p.aluno().id()).isEqualTo(7L);
            assertThat(p.escolaId()).isEqualTo(3L);
            assertThat(p.dia()).isEqualTo("2026-12-14");
            assertThat(p.situacao()).isEqualTo("atraso");
        });
    }
}
