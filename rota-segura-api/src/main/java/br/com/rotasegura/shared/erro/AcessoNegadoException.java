package br.com.rotasegura.shared.erro;

/** O usuário autenticado não tem permissão ou o recurso está fora do seu escopo. Vira 403. */
public class AcessoNegadoException extends ErroComCodigo {

    public AcessoNegadoException(String mensagem) {
        this(mensagem, null);
    }

    public AcessoNegadoException(String mensagem, String codigo) {
        super(mensagem, codigo);
    }
}
