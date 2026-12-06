package br.com.rotasegura.shared.erro;

/** O registro pedido não existe. A mensagem carrega só o tipo do recurso e o id, nunca dado pessoal. Vira 404. */
public class RecursoNaoEncontradoException extends ErroComCodigo {

    public RecursoNaoEncontradoException(String recurso, long id) {
        super("Recurso " + recurso + " com id " + id + " não encontrado", null);
    }

    /** Erro 404 vindo do CORE, com a mensagem e o código dele. */
    public RecursoNaoEncontradoException(String mensagem, String codigo) {
        super(mensagem, codigo);
    }
}
