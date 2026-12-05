package br.com.rotasegura.shared.integration.core;

/** Não há token para chamar o CORE (ex.: {@code ROTA_CORE_TOKEN} não configurado). */
public class CoreSemTokenException extends RuntimeException {

    public CoreSemTokenException(String mensagem) {
        super(mensagem);
    }
}
