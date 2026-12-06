package br.com.rotasegura.shared.erro;

import java.time.Duration;

/**
 * O CORE pediu para esperar (429). Não há nova tentativa automática: o erro sobe como 429, com o
 * {@code Retry-After} quando o CORE informar, e o front avisa o usuário.
 */
public class LimiteDeRequisicoesException extends ErroComCodigo {

    private final Duration aguardar;

    public LimiteDeRequisicoesException(String mensagem, String codigo, Duration aguardar) {
        super(mensagem, codigo);
        this.aguardar = aguardar;
    }

    /** Quanto esperar antes de tentar de novo, ou {@code null} se o CORE não informou. */
    public Duration getAguardar() {
        return aguardar;
    }
}
