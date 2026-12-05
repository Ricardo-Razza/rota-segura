package br.com.rotasegura.shared.erro;

/** A operação conflita com o estado atual (ex.: sincronização já em andamento). Vira 409. */
public class ConflitoException extends ErroComCodigo {

    public ConflitoException(String mensagem) {
        this(mensagem, null);
    }

    public ConflitoException(String mensagem, String codigo) {
        super(mensagem, codigo);
    }
}
