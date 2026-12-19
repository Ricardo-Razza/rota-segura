package br.com.rotasegura.cadastros.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.rotasegura.auth.application.PonteDePerfisCore;
import br.com.rotasegura.shared.erro.RecursoNaoEncontradoException;
import br.com.rotasegura.shared.integration.ChamadaResiliente;
import br.com.rotasegura.shared.integration.core.RecursoCore;
import br.com.rotasegura.shared.integration.core.RepasseCore;
import br.com.rotasegura.shared.integration.core.RepasseCore.RespostaCore;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;

/** Ajuste manual da presença pelo repasse: rotas aceitas, token do usuário e cache. Dados fictícios. */
class AjusteDePresencaTest {

    private static final byte[] CORPO = "{\"situacao\":\"presente\",\"observacao\":\"Ajuste fictício\"}".getBytes();

    private final RepasseCore core = mock(RepasseCore.class);
    private final ChamadaResiliente cache = mock(ChamadaResiliente.class);
    private final RepasseAoCore repasse = new RepasseAoCore(core, cache);
    private final Jwt jwt = Jwt.withTokenValue("token-ficticio").header("alg", "RS256")
            .claim("iss", "https://core.invalid").claim("tipo", "gestao").claim(PonteDePerfisCore.CLAIM_PERFIS, List.of("secretaria")).build();

    @ParameterizedTest
    @CsvSource({"PATCH,/frequencia/55", "POST,/frequencia/55/desfazer"})
    void gravarUsaOTokenDoUsuarioELimpaOCacheDaFrequencia(String metodo, String caminho) {
        responde(200);

        assertThat(chamar(metodo, caminho)).isEqualTo(200);

        verify(core).repassar(eq(HttpMethod.valueOf(metodo)), eq(caminho), any(), any(), any(), eq("token-ficticio"));
        verify(cache).invalidarRecentes(RecursoCore.FREQUENCIA);
        verify(cache).invalidarRecentes(RecursoCore.INDICADORES);
    }

    @ParameterizedTest
    @CsvSource({"403", "422"})
    void recusaDoCoreVoltaComoVeioSemMexerNoCache(int status) {
        responde(status);

        assertThat(chamar("PATCH", "/frequencia/55")).isEqualTo(status);
        verifyNoInteractions(cache);
    }

    @Test
    void verALinhaNaoMexeNoCache() {
        responde(200);

        assertThat(chamar("GET", "/frequencia/55")).isEqualTo(200);
        verifyNoInteractions(cache);
    }

    @ParameterizedTest
    @CsvSource({"GET,/frequencia", "DELETE,/frequencia/55", "POST,/frequencia/55", "GET,/frequencia/55/desfazer",
            "PATCH,/frequencia/abc", "POST,/frequencia/55/outra"})
    void outrasRotasDaFrequenciaNaoSaemDoPainel(String metodo, String caminho) {
        assertThatThrownBy(() -> chamar(metodo, caminho)).isInstanceOf(RecursoNaoEncontradoException.class);
        verifyNoInteractions(core);
    }

    private void responde(int status) {
        when(core.repassar(any(), any(), any(), any(), any(), any()))
                .thenReturn(new RespostaCore(status, MediaType.APPLICATION_JSON, "{}".getBytes()));
    }

    private int chamar(String metodo, String caminho) {
        return repasse.repassar(jwt, HttpMethod.valueOf(metodo), caminho, null, MediaType.APPLICATION_JSON, CORPO)
                .getStatusCode().value();
    }
}
