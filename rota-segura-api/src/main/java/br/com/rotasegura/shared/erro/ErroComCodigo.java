package br.com.rotasegura.shared.erro;

/**
 * Base dos erros que chegam ao usuário. O {@code codigo} é o código do contrato da API v1 (ex.: {@code nao_encontrado},
 * {@code sem_permissao}) quando o erro veio do CORE; o front usa para escolher a mensagem certa. Nulo nos erros
 * gerados pelo próprio painel.
 * <p>
 * A mensagem pode vir do CORE: vai para a resposta (o usuário está autorizado a vê-la), mas nunca para o log.
 */
public abstract class ErroComCodigo extends RuntimeException {

    private final String codigo;

    protected ErroComCodigo(String mensagem, String codigo) {
        super(mensagem);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
