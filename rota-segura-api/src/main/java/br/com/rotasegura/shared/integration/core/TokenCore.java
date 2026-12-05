package br.com.rotasegura.shared.integration.core;

import java.util.Objects;

/**
 * Token enviado ao CORE no cabeçalho {@code Authorization: Bearer}.
 *
 * @param valor      o JWT, sem o prefixo "Bearer"
 * @param identidade identificador confiável de quem chama (ex.: {@code sub} de um JWT já validado). Separa o cache
 *                   por usuário: o CORE responde conforme as permissões e escolas de cada um. Nunca pode vir de um
 *                   token não validado.
 */
public record TokenCore(String valor, String identidade) {

    public TokenCore {
        Objects.requireNonNull(valor, "valor");
        Objects.requireNonNull(identidade, "identidade");
    }

    /** Não expõe o token em logs nem em mensagens de erro. */
    @Override
    public String toString() {
        return "TokenCore[identidade=" + identidade + "]";
    }
}
