package br.com.rotasegura.shared.integration.core;

import br.com.rotasegura.shared.erro.AcessoNegadoException;
import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
import br.com.rotasegura.shared.erro.ConflitoException;
import br.com.rotasegura.shared.erro.LimiteDeRequisicoesException;
import br.com.rotasegura.shared.erro.NaoAutenticadoException;
import br.com.rotasegura.shared.erro.RecursoNaoEncontradoException;
import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.HttpClientErrorException;

/**
 * Converte os erros 4xx do CORE nas exceções do painel, mantendo o {@code codigo} original.
 * <p>
 * Formato do contrato: {@code {"erro":{"codigo","mensagem","campos"}}}. O OpenAPI gerado descreve o formato padrão
 * do Laravel ({@code {"message","errors"}}); os dois são aceitos. Sem corpo legível, usa uma mensagem padrão.
 * O corpo e a mensagem nunca vão para o log (podem citar dado pessoal); só o status e o código.
 */
final class TradutorDeErrosCore {

    private static final Logger log = LoggerFactory.getLogger(TradutorDeErrosCore.class);
    private static final ObjectMapper JSON = new ObjectMapper();

    private TradutorDeErrosCore() {
    }

    /**
     * @param tokenDeServico a chamada usou o token de serviço (ou nenhum): aí um 401 é problema de configuração
     */
    static RuntimeException traduzir(HttpClientErrorException e, RecursoCore recurso, boolean tokenDeServico) {
        int status = e.getStatusCode().value();
        Corpo corpo = ler(e.getResponseBodyAsString());
        String codigo = corpo.codigo();
        String mensagem = corpo.mensagem() != null ? corpo.mensagem() : mensagemPadrao(status);

        return switch (status) {
            case 401 -> {
                if (tokenDeServico) {
                    log.error("O CORE recusou o token de serviço (401). Confira ROTA_CORE_TOKEN. recurso={} codigo={}",
                            recurso.nome(), codigo);
                    yield new ApiExternaIndisponivelException(recurso.nome(), e);
                }
                yield new NaoAutenticadoException(mensagem, codigo);
            }
            case 403 -> new AcessoNegadoException(mensagem, codigo);
            case 404 -> new RecursoNaoEncontradoException(mensagem, codigo);
            case 409 -> new ConflitoException(mensagem, codigo);
            case 422 -> new RequisicaoInvalidaException(mensagem, codigo, corpo.campos());
            case 429 -> {
                log.warn("O CORE pediu para aguardar (429). recurso={}", recurso.nome());
                yield new LimiteDeRequisicoesException(mensagem, codigo, retryAfter(e.getResponseHeaders()));
            }
            default -> new RequisicaoInvalidaException(mensagem, codigo);
        };
    }

    private static String mensagemPadrao(int status) {
        return switch (status) {
            case 401 -> "Faça login para continuar.";
            case 403 -> "Você não tem permissão para esta operação.";
            case 404 -> "Não encontrado.";
            case 409 -> "A operação conflita com o estado atual.";
            case 422 -> "Há campos inválidos.";
            case 429 -> "Muitas requisições. Aguarde um pouco e tente de novo.";
            default -> "Requisição inválida.";
        };
    }

    /** Segundos do cabeçalho {@code Retry-After}; o formato de data HTTP não é usado pelo CORE e é ignorado. */
    private static Duration retryAfter(HttpHeaders headers) {
        String valor = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
        if (valor == null) {
            return null;
        }
        try {
            long segundos = Long.parseLong(valor.strip());
            return segundos >= 0 ? Duration.ofSeconds(segundos) : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Corpo ler(String texto) {
        if (texto == null || texto.isBlank()) {
            return Corpo.VAZIO;
        }
        JsonNode raiz;
        try {
            raiz = JSON.readTree(texto);
        } catch (Exception ex) {
            return Corpo.VAZIO;
        }
        if (raiz == null || !raiz.isObject()) {
            return Corpo.VAZIO;
        }
        JsonNode erro = raiz.get("erro");
        if (erro != null && erro.isObject()) {
            return new Corpo(texto(erro.get("codigo")), texto(erro.get("mensagem")), campos(erro.get("campos")));
        }
        // Formato padrão do Laravel, descrito no OpenAPI gerado.
        return new Corpo(null, texto(raiz.get("message")), campos(raiz.get("errors")));
    }

    private static String texto(JsonNode no) {
        return no != null && no.isValueNode() && !no.asText().isBlank() ? no.asText() : null;
    }

    /** Aceita {@code {"campo": ["msg", ...]}} e {@code {"campo": "msg"}}. */
    private static Map<String, List<String>> campos(JsonNode no) {
        if (no == null || !no.isObject()) {
            return Map.of();
        }
        Map<String, List<String>> campos = new LinkedHashMap<>();
        no.properties().forEach(entrada -> {
            List<String> mensagens = new ArrayList<>();
            JsonNode valor = entrada.getValue();
            if (valor.isArray()) {
                valor.forEach(item -> {
                    if (item.isValueNode()) {
                        mensagens.add(item.asText());
                    }
                });
            } else if (valor.isValueNode()) {
                mensagens.add(valor.asText());
            }
            campos.put(entrada.getKey(), List.copyOf(mensagens));
        });
        return campos;
    }

    private record Corpo(String codigo, String mensagem, Map<String, List<String>> campos) {
        static final Corpo VAZIO = new Corpo(null, null, Map.of());
    }
}
