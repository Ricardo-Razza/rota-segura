package br.com.rotasegura.shared.erro;

import java.util.List;
import java.util.Map;

/**
 * Parâmetros da requisição fora do permitido. Vira 400; quando é erro de validação do CORE (com {@code campos}),
 * vira 422, para o formulário marcar cada campo.
 */
public class RequisicaoInvalidaException extends ErroComCodigo {

    private final Map<String, List<String>> campos;

    public RequisicaoInvalidaException(String mensagem) {
        super(mensagem, null);
        this.campos = null;
    }

    /** Outro 4xx do CORE (ex.: 400), sem mensagens por campo. */
    public RequisicaoInvalidaException(String mensagem, String codigo) {
        super(mensagem, codigo);
        this.campos = null;
    }

    /** Erro 422 do CORE: {@code campos} traz as mensagens de cada campo inválido (pode ser vazio, nunca nulo). */
    public RequisicaoInvalidaException(String mensagem, String codigo, Map<String, List<String>> campos) {
        super(mensagem, codigo);
        this.campos = campos == null ? Map.of() : Map.copyOf(campos);
    }

    /** Mensagens por campo, ou {@code null} quando não é um erro de validação. */
    public Map<String, List<String>> getCampos() {
        return campos;
    }

    public boolean isValidacao() {
        return campos != null;
    }
}
