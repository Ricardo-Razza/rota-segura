package br.com.rotasegura.auth.web;

import br.com.rotasegura.auth.application.AuthExceptions.CredenciaisInvalidasException;
import br.com.rotasegura.auth.application.AuthExceptions.MuitasTentativasException;
import br.com.rotasegura.auth.application.AuthExceptions.RefreshInvalidoException;
import br.com.rotasegura.shared.web.RespostaDeErro;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Erros do fluxo de autenticação no formato do contrato ({@link RespostaDeErro}). */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthExceptionHandler {

    @ExceptionHandler(CredenciaisInvalidasException.class)
    ResponseEntity<RespostaDeErro> credenciaisInvalidas(CredenciaisInvalidasException e) {
        return RespostaDeErro.resposta(HttpStatus.UNAUTHORIZED, "credenciais_invalidas", e.getMessage());
    }

    @ExceptionHandler(RefreshInvalidoException.class)
    ResponseEntity<RespostaDeErro> refreshInvalido(RefreshInvalidoException e) {
        return RespostaDeErro.resposta(HttpStatus.UNAUTHORIZED, "sessao_expirada", e.getMessage());
    }

    @ExceptionHandler(MuitasTentativasException.class)
    ResponseEntity<RespostaDeErro> muitasTentativas(MuitasTentativasException e) {
        return RespostaDeErro.resposta(HttpStatus.TOO_MANY_REQUESTS, "muitas_tentativas", e.getMessage());
    }
}
