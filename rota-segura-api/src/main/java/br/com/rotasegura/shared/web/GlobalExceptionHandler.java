package br.com.rotasegura.shared.web;

import br.com.rotasegura.shared.erro.AcessoNegadoException;
import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
import br.com.rotasegura.shared.erro.ConflitoException;
import br.com.rotasegura.shared.erro.ErroComCodigo;
import br.com.rotasegura.shared.erro.LimiteDeRequisicoesException;
import br.com.rotasegura.shared.erro.NaoAutenticadoException;
import br.com.rotasegura.shared.erro.RecursoNaoEncontradoException;
import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Erros no formato do contrato da API v1 ({@link RespostaDeErro}): {@code {"erro":{"codigo","mensagem","campos"}}}.
 * Erros vindos do CORE mantêm o código original. As respostas nunca carregam stack trace.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiExternaIndisponivelException.class)
    ResponseEntity<RespostaDeErro> apiExternaIndisponivel(ApiExternaIndisponivelException e) {
        return RespostaDeErro.resposta(HttpStatus.SERVICE_UNAVAILABLE, "fonte_indisponivel",
                "A fonte de dados está indisponível no momento. Tente de novo em instantes.");
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<RespostaDeErro> naoEncontrado(RecursoNaoEncontradoException e) {
        return resposta(HttpStatus.NOT_FOUND, "nao_encontrado", e);
    }

    @ExceptionHandler(RequisicaoInvalidaException.class)
    ResponseEntity<RespostaDeErro> requisicaoInvalida(RequisicaoInvalidaException e) {
        if (e.isValidacao()) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).contentType(MediaType.APPLICATION_JSON)
                    .body(RespostaDeErro.de(codigo(e, "validacao"), e.getMessage(), e.getCampos()));
        }
        return resposta(HttpStatus.BAD_REQUEST, "requisicao_invalida", e);
    }

    @ExceptionHandler(ConflitoException.class)
    ResponseEntity<RespostaDeErro> conflito(ConflitoException e) {
        return resposta(HttpStatus.CONFLICT, "conflito", e);
    }

    @ExceptionHandler(AcessoNegadoException.class)
    ResponseEntity<RespostaDeErro> foraDoEscopo(AcessoNegadoException e) {
        return resposta(HttpStatus.FORBIDDEN, "acesso_negado", e);
    }

    /** O CORE recusou o token do usuário: o front renova o login. */
    @ExceptionHandler(NaoAutenticadoException.class)
    ResponseEntity<RespostaDeErro> naoAutenticadoNoCore(NaoAutenticadoException e) {
        return resposta(HttpStatus.UNAUTHORIZED, "nao_autenticado", e);
    }

    /** O CORE pediu para aguardar: repassa o 429 e o Retry-After, sem nova tentativa automática. */
    @ExceptionHandler(LimiteDeRequisicoesException.class)
    ResponseEntity<RespostaDeErro> limiteDeRequisicoes(LimiteDeRequisicoesException e) {
        ResponseEntity.BodyBuilder resposta = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON);
        if (e.getAguardar() != null) {
            resposta.header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getAguardar().toSeconds()));
        }
        return resposta.body(RespostaDeErro.de(codigo(e, "muitas_requisicoes"), e.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<RespostaDeErro> acessoNegado(AccessDeniedException e) {
        return RespostaDeErro.resposta(HttpStatus.FORBIDDEN, "acesso_negado",
                "Você não tem permissão para esta operação.");
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<RespostaDeErro> naoAutenticado(AuthenticationException e) {
        return RespostaDeErro.resposta(HttpStatus.UNAUTHORIZED, "nao_autenticado",
                "Token ausente, inválido ou expirado.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<RespostaDeErro> erroInesperado(Exception e) {
        // Só o tipo da exceção vai para o log: a mensagem pode conter dado pessoal.
        log.error("Erro inesperado: {}", e.getClass().getName());
        return RespostaDeErro.resposta(HttpStatus.INTERNAL_SERVER_ERROR, "erro_interno", "Ocorreu um erro inesperado.");
    }

    /**
     * Exceções do próprio Spring MVC (parâmetro inválido, método não suportado, corpo ilegível...): mesmo formato.
     * A mensagem é fixa por status: a do Spring vem em inglês e pode repetir o valor enviado.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        HttpHeaders cabecalhos = new HttpHeaders();
        if (headers != null) {
            cabecalhos.putAll(headers);
        }
        cabecalhos.setContentType(MediaType.APPLICATION_JSON);
        return ResponseEntity.status(statusCode).headers(cabecalhos)
                .body(RespostaDeErro.de(codigoPorStatus(statusCode), mensagemPorStatus(statusCode)));
    }

    private static String codigoPorStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "requisicao_invalida";
            case 404 -> "nao_encontrado";
            case 405 -> "metodo_nao_permitido";
            case 406, 415 -> "formato_nao_suportado";
            case 503 -> "fonte_indisponivel";
            default -> status.is5xxServerError() ? "erro_interno" : "requisicao_invalida";
        };
    }

    private static String mensagemPorStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "Requisição inválida. Confira os parâmetros enviados.";
            case 404 -> "Endereço não encontrado.";
            case 405 -> "Operação não permitida neste endereço.";
            case 406, 415 -> "Formato não suportado.";
            case 503 -> "Serviço indisponível no momento. Tente de novo em instantes.";
            default -> status.is5xxServerError() ? "Ocorreu um erro inesperado." : "Requisição inválida.";
        };
    }

    private static ResponseEntity<RespostaDeErro> resposta(HttpStatus status, String codigoPadrao, ErroComCodigo e) {
        return RespostaDeErro.resposta(status, codigo(e, codigoPadrao), e.getMessage());
    }

    private static String codigo(ErroComCodigo e, String padrao) {
        return e.getCodigo() != null ? e.getCodigo() : padrao;
    }
}
