package br.com.rotasegura.shared.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Corpo de erro do painel, no mesmo formato do contrato da API v1 do CORE:
 * {@code {"erro":{"codigo","mensagem","campos"}}}. Assim o front trata um formato só, venha o erro do CORE ou do
 * painel. Nunca carrega dado pessoal (exceto mensagens do CORE, que o usuário já está autorizado a ver) nem stack trace.
 */
public record RespostaDeErro(Erro erro) {

    /**
     * @param codigo   código estável em snake_case (o do CORE, quando o erro veio dele)
     * @param mensagem texto para o usuário
     * @param campos   mensagens por campo, só em erro de validação
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Erro(String codigo, String mensagem, Map<String, List<String>> campos) {
    }

    public static RespostaDeErro de(String codigo, String mensagem) {
        return new RespostaDeErro(new Erro(codigo, mensagem, null));
    }

    public static RespostaDeErro de(String codigo, String mensagem, Map<String, List<String>> campos) {
        return new RespostaDeErro(new Erro(codigo, mensagem, campos));
    }

    /** Resposta HTTP com este corpo em JSON. */
    public static ResponseEntity<RespostaDeErro> resposta(HttpStatusCode status, String codigo, String mensagem) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(de(codigo, mensagem));
    }
}
