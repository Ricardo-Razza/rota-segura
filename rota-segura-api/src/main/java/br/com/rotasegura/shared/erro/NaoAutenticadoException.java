package br.com.rotasegura.shared.erro;

/**
 * O CORE recusou o token do usuário (401): o front precisa renovar o login. Vira 401.
 * Com o token de serviço da Etapa 1 o 401 não chega aqui: vira {@link ApiExternaIndisponivelException}, porque o
 * problema é de configuração e não da sessão do usuário.
 */
public class NaoAutenticadoException extends ErroComCodigo {

    public NaoAutenticadoException(String mensagem, String codigo) {
        super(mensagem, codigo);
    }
}
