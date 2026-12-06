package br.com.rotasegura.presenca.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.rotasegura.shared.integration.core.CoreFalso;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** {@link CalendarioEscolarDoCore} contra um CORE falso. Todos os dados são fictícios. */
class CalendarioEscolarDoCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private CalendarioEscolarDoCore calendario;

    @BeforeEach
    void montar() {
        calendario = new CalendarioEscolarDoCore(new CoreFalso(CORE.baseUrl()).cliente);
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas")).willReturn(okJson("""
                {"data":[{"id":1,"nome":"Escola Fictícia A"},{"id":2,"nome":"Escola Fictícia B"}],
                 "meta":{"page":1,"per_page":100,"total":2}}""")));
    }

    private static void stubCalendario(long escola, String dias) {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/escolas/" + escola + "/calendario"))
                .willReturn(okJson("{\"data\":[" + dias + "]}")));
    }

    private static String dia(String data, String tipo, boolean cobraPresenca, int turno) {
        return """
                {"id":1,"escola_id":1,"dia":"%s","turno":{"id":%d,"nome":"Turno"},"tipo":"%s",
                 "cobra_presenca":%s,"descricao":null,"horario_inicio":null,"horario_fim":null}"""
                .formatted(data, turno, tipo, cobraPresenca);
    }

    @Test
    void diasQueCobramPresencaEmAlgumaEscolaSaoLetivos() {
        stubCalendario(1, String.join(",",
                dia("2026-03-09", "letivo", true, 1),
                dia("2026-03-09", "letivo", true, 2),
                dia("2026-03-10", "feriado", false, 1),
                dia("2026-03-14", "sabado_letivo", true, 1)));
        stubCalendario(2, dia("2026-03-11", "letivo", true, 1));

        var letivos = calendario.diasLetivos(2026);

        assertThat(letivos).hasValueSatisfying(dias -> assertThat(dias).containsExactlyInAnyOrder(
                LocalDate.of(2026, 3, 9), LocalDate.of(2026, 3, 11), LocalDate.of(2026, 3, 14)));
        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/escolas/1/calendario"))
                .withQueryParam("inicio", equalTo("2026-01-01"))
                .withQueryParam("fim", equalTo("2026-12-31")));
    }

    @Test
    void escolaSemCalendarioGeradoNaoAnulaAsOutras() {
        stubCalendario(1, dia("2026-03-09", "letivo", true, 1));
        stubCalendario(2, "");

        assertThat(calendario.diasLetivos(2026)).hasValue(java.util.Set.of(LocalDate.of(2026, 3, 9)));
    }

    @Test
    void nenhumaEscolaComOAnoGeradoDevolveVazio() {
        stubCalendario(1, "");
        stubCalendario(2, "");

        assertThat(calendario.diasLetivos(2027)).isEmpty();
    }

    @Test
    void diaEmFormatoInesperadoEIgnorado() {
        stubCalendario(1, String.join(",", dia("sem-data", "letivo", true, 1), dia("2026-03-09", "letivo", true, 1)));
        stubCalendario(2, "");

        assertThat(calendario.diasLetivos(2026)).hasValue(java.util.Set.of(LocalDate.of(2026, 3, 9)));
    }
}
