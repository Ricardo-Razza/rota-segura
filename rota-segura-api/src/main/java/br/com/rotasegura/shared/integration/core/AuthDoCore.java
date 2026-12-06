package br.com.rotasegura.shared.integration.core;

import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Login de gestão no CORE, chamado pelo BFF com {@code cliente=aplicativo}: o refresh volta no corpo e o painel o
 * guarda no próprio cookie HttpOnly. Erros 4xx sobem como {@link HttpClientErrorException} para quem chama decidir
 * (credencial errada, refresh reutilizado); falha de rede ou 5xx vira {@link ApiExternaIndisponivelException}.
 * Nada aqui vai para log: corpo e tokens são sensíveis.
 */
@Component
public class AuthDoCore {

    private static final String RECURSO = "core-auth";
    /** Validade do token de acesso do CORE quando a resposta não informa (15 min, ver CLAUDE.md). */
    private static final long VALIDADE_PADRAO = 900;

    private final RestClient restClient;

    public AuthDoCore(RestClient coreRestClient) {
        this.restClient = coreRestClient;
    }

    /** Tokens de uma sessão do CORE. */
    public record SessaoCore(String accessToken, long expiraEmSegundos, String refreshToken) {
        @Override
        public String toString() {
            return "SessaoCore[***]";
        }
    }

    public SessaoCore entrar(String email, String senha) {
        return sessao(post("/auth/entrar", Map.of("email", email, "senha", senha, "cliente", "aplicativo")));
    }

    /** Refresh rotativo: o anterior deixa de valer; reutilizado, o CORE encerra a sessão inteira (401). */
    public SessaoCore renovar(String refreshToken) {
        return sessao(post("/auth/renovar", Map.of("refresh_token", refreshToken)));
    }

    /** Encerra a sessão no CORE. Falha aqui não impede a saída do painel. */
    public void sair(String refreshToken) {
        try {
            post("/auth/sair", Map.of("refresh_token", refreshToken));
        } catch (RuntimeException e) {
            // A sessão no CORE vence sozinha; o cookie do painel é apagado de qualquer jeito.
        }
    }

    /** Nome do usuário dono do token, pelo {@code /me} do CORE. */
    public String nome(String accessToken) {
        JsonNode corpo = chamar(() -> restClient.get().uri("/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve().body(JsonNode.class));
        return dados(corpo).path("nome").asText(null);
    }

    private JsonNode post(String caminho, Map<String, String> corpo) {
        return chamar(() -> restClient.post().uri(caminho).body(corpo).retrieve().body(JsonNode.class));
    }

    private static JsonNode chamar(Supplier<JsonNode> chamada) {
        try {
            return chamada.get();
        } catch (HttpClientErrorException e) {
            throw e;
        } catch (RestClientException e) {
            throw new ApiExternaIndisponivelException(RECURSO, e);
        }
    }

    // shortcut: o OpenAPI não descreve a resposta de entrar/renovar (só "object"); lê access_token/refresh_token/
    // expires_in com ou sem envelope "data". Confirmar com o Renan e trocar por record quando o OpenAPI trouxer.
    private static SessaoCore sessao(JsonNode corpo) {
        JsonNode dados = dados(corpo);
        String acesso = dados.path("access_token").asText(dados.path("token").asText(null));
        String refresh = dados.path("refresh_token").asText(null);
        if (acesso == null || refresh == null) {
            throw new ApiExternaIndisponivelException(RECURSO,
                    new IllegalStateException("Resposta de login do CORE sem token de acesso ou refresh."));
        }
        return new SessaoCore(acesso, dados.path("expires_in").asLong(VALIDADE_PADRAO), refresh);
    }

    private static JsonNode dados(JsonNode corpo) {
        if (corpo == null) {
            return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
        }
        return corpo.has("data") ? corpo.get("data") : corpo;
    }
}
