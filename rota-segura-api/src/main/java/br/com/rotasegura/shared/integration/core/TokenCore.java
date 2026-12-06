package br.com.rotasegura.shared.integration.core;

import java.util.Objects;

/**
 * Token enviado ao CORE no cabeçalho {@code Authorization: Bearer}.
 *
 * @param valor      o JWT, sem o prefixo "Bearer"
 * @param identidade identificador confiável de quem chama (ex.: {@code sub} de um JWT já validado). Separa o cache
 *                   por usuário: o CORE responde conforme as permissões e escolas de cada um. Nunca pode vir de um
 *                   token não validado.
 * @param servico    verdadeiro para o token de serviço da Etapa 1: um 401 do CORE é então erro de configuração,
 *                   não sessão vencida do usuário
 */
public record TokenCore(String valor, String identidade, boolean servico) {

    public TokenCore {
        Objects.requireNonNull(valor, "valor");
        Objects.requireNonNull(identidade, "identidade");
    }

    /** Token de um usuário. */
    public TokenCore(String valor, String identidade) {
        this(valor, identidade, false);
    }

    /** Não expõe o token em logs nem em mensagens de erro. */
    @Override
    public String toString() {
        return "TokenCore[identidade=" + identidade + "]";
    }
}
