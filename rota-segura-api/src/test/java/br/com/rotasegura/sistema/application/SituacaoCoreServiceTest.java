package br.com.rotasegura.sistema.application;

import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.serviceUnavailable;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.ClienteCore;
import br.com.rotasegura.shared.integration.core.CoreFalso;
import br.com.rotasegura.shared.integration.core.RecursoCore;
import br.com.rotasegura.shared.integration.core.recurso.SituacaoCoreDto;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** {@link SituacaoCoreService} contra um CORE falso. Dados fictícios. */
class SituacaoCoreServiceTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    @Test
    void leASituacaoPelaRotaPublicaSemToken() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/situacao")).willReturn(okJson("""
                {"data":{"sistema":"Rota Segura CORE","versao":"2026.12.04-ficticio","ambiente":"homologacao",
                 "data_hora":"2026-12-05T10:00:00-03:00"}}""")));

        var situacao = new SituacaoCoreService(new CoreFalso(CORE.baseUrl()).cliente).situacao();

        assertThat(situacao.sistema()).isEqualTo("Rota Segura CORE");
        assertThat(situacao.versao()).isEqualTo("2026.12.04-ficticio");
        assertThat(situacao.ambiente()).isEqualTo("homologacao");
        assertThat(situacao.dataHora()).isEqualTo("2026-12-05T10:00:00-03:00");
        assertThat(situacao.obtidoEm()).isNotNull();
        assertThat(situacao.desatualizado()).isFalse();
        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/situacao")).withHeader("Authorization", absent()));
    }

    @Test
    void coreForaDoArSemValorAnteriorEhIndisponivel() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/situacao")).willReturn(serviceUnavailable()));

        var servico = new SituacaoCoreService(new CoreFalso(CORE.baseUrl()).cliente);

        assertThatThrownBy(servico::situacao).isInstanceOf(ApiExternaIndisponivelException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void ultimoValorBomChegaMarcadoComoDesatualizado() {
        ClienteCore core = mock(ClienteCore.class);
        Instant antes = Instant.parse("2026-12-05T12:00:00Z");
        when(core.publica(eq(RecursoCore.SITUACAO), eq("/situacao"), any())).thenReturn((ResultadoCache) new ResultadoCache<>(
                new SituacaoCoreDto("Rota Segura CORE", "v1", "homologacao", null), antes, true));

        var situacao = new SituacaoCoreService(core).situacao();

        assertThat(situacao.desatualizado()).isTrue();
        assertThat(situacao.obtidoEm()).isEqualTo(antes);
    }

    @Test
    @SuppressWarnings("unchecked")
    void respostaSemDadosViraSituacaoVazia() {
        ClienteCore core = mock(ClienteCore.class);
        when(core.publica(eq(RecursoCore.SITUACAO), eq("/situacao"), any()))
                .thenReturn((ResultadoCache) new ResultadoCache<>(null, Instant.EPOCH, false));

        assertThat(new SituacaoCoreService(core).situacao().sistema()).isNull();
    }
}
