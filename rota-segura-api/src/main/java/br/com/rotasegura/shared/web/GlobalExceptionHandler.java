package br.com.rotasegura.shared.web;

import br.com.rotasegura.shared.erro.AcessoNegadoException;
import br.com.rotasegura.shared.erro.ConflitoException;
import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
import br.com.rotasegura.shared.erro.ErroComCodigo;
import br.com.rotasegura.shared.erro.LimiteDeRequisicoesException;
import br.com.rotasegura.shared.erro.NaoAutenticadoException;
import br.com.rotasegura.shared.erro.RecursoNaoEncontradoException;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Erros no formato ProblemDetail (RFC 9457). As respostas nunca carregam dado pessoal nem stack trace.
 * Erros vindos do CORE levam também o {@code codigo} original e, na validação, os {@code campos}.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiExternaIndisponivelException.class)
    ProblemDetail apiExternaIndisponivel(ApiExternaIndisponivelException e) {
        ProblemDetail problema = problema(HttpStatus.SERVICE_UNAVAILABLE, "Fonte de dados indisponível",
                "A fonte de dados está indisponível no momento. Tente de novo em instantes.",
                "api-externa-indisponivel");
        problema.setProperty("recurso", e.getRecurso());
        return problema;
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException e) {
        return comCodigo(problema(HttpStatus.NOT_FOUND, "Recurso não encontrado", e.getMessage(), "nao-encontrado"), e);
    }

    @ExceptionHandler(RequisicaoInvalidaException.class)
    ProblemDetail requisicaoInvalida(RequisicaoInvalidaException e) {
        if (e.isValidacao()) {
            ProblemDetail problema = problema(HttpStatus.UNPROCESSABLE_ENTITY, "Campos inválidos", e.getMessage(),
                    "validacao");
            problema.setProperty("campos", e.getCampos());
            return comCodigo(problema, e);
        }
        return comCodigo(problema(HttpStatus.BAD_REQUEST, "Requisição inválida", e.getMessage(), "requisicao-invalida"),
                e);
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException e) {
        return comCodigo(problema(HttpStatus.CONFLICT, "Conflito", e.getMessage(), "conflito"), e);
    }

    @ExceptionHandler(AcessoNegadoException.class)
    ProblemDetail foraDoEscopo(AcessoNegadoException e) {
        return comCodigo(problema(HttpStatus.FORBIDDEN, "Acesso negado", e.getMessage(), "acesso-negado"), e);
    }

    /** O CORE recusou o token do usuário: o front renova o login. */
    @ExceptionHandler(NaoAutenticadoException.class)
    ProblemDetail naoAutenticadoNoCore(NaoAutenticadoException e) {
        return comCodigo(problema(HttpStatus.UNAUTHORIZED, "Não autenticado", e.getMessage(), "nao-autenticado"), e);
    }

    /** O CORE pediu para aguardar: repassa o 429 e o Retry-After, sem nova tentativa automática. */
    @ExceptionHandler(LimiteDeRequisicoesException.class)
    ResponseEntity<ProblemDetail> limiteDeRequisicoes(LimiteDeRequisicoesException e) {
        ProblemDetail problema = comCodigo(problema(HttpStatus.TOO_MANY_REQUESTS, "Muitas requisições", e.getMessage(),
                "limite-de-requisicoes"), e);
        ResponseEntity.BodyBuilder resposta = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS);
        if (e.getAguardar() != null) {
            resposta.header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getAguardar().toSeconds()));
            problema.setProperty("aguardarSegundos", e.getAguardar().toSeconds());
        }
        return resposta.body(problema);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail acessoNegado(AccessDeniedException e) {
        return problema(HttpStatus.FORBIDDEN, "Acesso negado",
                "Você não tem permissão para esta operação.", "acesso-negado");
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail naoAutenticado(AuthenticationException e) {
        return problema(HttpStatus.UNAUTHORIZED, "Não autenticado",
                "Token ausente, inválido ou expirado.", "nao-autenticado");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail erroInesperado(Exception e) {
        // Só o tipo da exceção vai para o log: a mensagem pode conter dado pessoal.
        log.error("Erro inesperado: {}", e.getClass().getName());
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno", "Ocorreu um erro inesperado.", "interno");
    }

    private static ProblemDetail comCodigo(ProblemDetail problema, ErroComCodigo e) {
        if (e.getCodigo() != null) {
            problema.setProperty("codigo", e.getCodigo());
        }
        return problema;
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe, String tipo) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        problema.setType(URI.create("urn:rota-segura:erro:" + tipo));
        return problema;
    }
}
