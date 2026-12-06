package br.com.rotasegura.shared.integration.core;

import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Repassa uma chamada das telas de cadastro ao CORE com o token do próprio usuário: quem decide a permissão e
 * registra a autoria é o CORE. Quem chama já validou o caminho (lista fechada) e o método. Corpo e token nunca vão
 * para log. 4xx do CORE volta como veio (mesmo formato de erro do contrato); 5xx ou falha de rede vira
 * {@link ApiExternaIndisponivelException}, sem expor o corpo do erro interno.
 */
@Component
public class RepasseCore {

    private static final String RECURSO = "core-cadastros";

    private final RestClient restClient;
    private final ClienteCoreProperties props;

    public RepasseCore(RestClient coreRestClient, ClienteCoreProperties props) {
        this.restClient = coreRestClient;
        this.props = props;
    }

    /** Resposta do CORE repassada ao front. */
    public record RespostaCore(int status, MediaType tipo, byte[] corpo) {
        @Override
        public String toString() {
            return "RespostaCore[status=" + status + "]";
        }
    }

    /**
     * @param caminho      caminho já validado, ex.: {@code /usuarios/7}
     * @param consulta     query string já codificada (ou nulo)
     * @param tipoDoCorpo  content-type do corpo enviado (ou nulo)
     */
    public RespostaCore repassar(HttpMethod metodo, String caminho, String consulta, MediaType tipoDoCorpo,
                                 byte[] corpo, String tokenDoUsuario) {
        URI uri = URI.create(props.baseUrl() + caminho + (consulta == null || consulta.isEmpty() ? "" : "?" + consulta));
        RespostaCore resposta;
        try {
            RestClient.RequestBodySpec pedido = restClient.method(metodo).uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDoUsuario);
            if (corpo != null && corpo.length > 0) {
                pedido.contentType(tipoDoCorpo == null ? MediaType.APPLICATION_JSON : tipoDoCorpo).body(corpo);
            }
            resposta = pedido.exchange((req, res) -> new RespostaCore(res.getStatusCode().value(),
                    res.getHeaders().getContentType(), res.getBody().readAllBytes()), true);
        } catch (RestClientException e) {
            throw new ApiExternaIndisponivelException(RECURSO, e);
        }
        if (resposta.status() >= 500) {
            throw new ApiExternaIndisponivelException(RECURSO,
                    new IllegalStateException("CORE respondeu " + resposta.status()));
        }
        return resposta;
    }
}
