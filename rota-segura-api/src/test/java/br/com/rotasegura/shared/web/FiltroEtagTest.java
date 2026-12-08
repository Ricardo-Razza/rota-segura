package br.com.rotasegura.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class FiltroEtagTest {

    private final FiltroEtag filtro = new FiltroEtag();

    private static FilterChain responde(String corpo) {
        return (req, res) -> {
            HttpServletResponse resposta = (HttpServletResponse) res;
            resposta.setHeader("Cache-Control", "no-store");
            resposta.setStatus(200);
            resposta.getOutputStream().write(corpo.getBytes(StandardCharsets.UTF_8));
        };
    }

    private MockHttpServletResponse executar(String metodo, String caminho, String ifNoneMatch, String corpo)
            throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest(metodo, caminho);
        if (ifNoneMatch != null) {
            pedido.addHeader("If-None-Match", ifNoneMatch);
        }
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        filtro.doFilter(pedido, resposta, responde(corpo));
        return resposta;
    }

    @Test
    void geraEtagMesmoComNoStoreEResponde304QuandoNadaMudou() throws Exception {
        MockHttpServletResponse primeira = executar("GET", "/api/v1/veiculos/status", null, "{\"total\":3}");
        String etag = primeira.getHeader("ETag");
        assertThat(etag).isNotBlank();
        assertThat(primeira.getContentAsString()).isEqualTo("{\"total\":3}");
        assertThat(primeira.getHeader("Cache-Control")).isEqualTo("no-store");

        MockHttpServletResponse segunda = executar("GET", "/api/v1/veiculos/status", etag, "{\"total\":3}");
        assertThat(segunda.getStatus()).isEqualTo(304);
        assertThat(segunda.getContentAsByteArray()).isEmpty();

        MockHttpServletResponse mudou = executar("GET", "/api/v1/veiculos/status", etag, "{\"total\":4}");
        assertThat(mudou.getStatus()).isEqualTo(200);
        assertThat(mudou.getContentAsString()).isEqualTo("{\"total\":4}");
        assertThat(mudou.getHeader("ETag")).isNotEqualTo(etag);
    }

    @Test
    void foraDosGetDaApiNaoMexe() throws Exception {
        assertThat(executar("POST", "/api/v1/alertas/1/verificar", null, "{}").getHeader("ETag")).isNull();
        assertThat(executar("GET", "/api/v1/stream", null, "x").getHeader("ETag")).isNull();
        assertThat(executar("GET", "/api/v1/relatorios/frequencia.csv", null, "a;b").getHeader("ETag")).isNull();
        assertThat(executar("GET", "/api/v1/auth/me", null, "{}").getHeader("ETag")).isNull();
        assertThat(executar("GET", "/api/v1/core/alunos", null, "{}").getHeader("ETag")).isNull();
    }
}
