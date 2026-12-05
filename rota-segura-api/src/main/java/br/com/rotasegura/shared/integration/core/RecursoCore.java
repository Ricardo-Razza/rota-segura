package br.com.rotasegura.shared.integration.core;

import br.com.rotasegura.shared.integration.RecursoProtegido;

/**
 * Recursos da API v1 do CORE. Cada um tem circuit breaker, retry e cache próprios, separados dos da PoC
 * (os nomes começam com {@code core-}). Novos recursos entram junto com o card que os usa.
 */
public enum RecursoCore implements RecursoProtegido {
    /** {@code GET /situacao}: rota pública que confirma que o CORE está no ar. */
    SITUACAO("core-situacao", true),
    ESCOLAS("core-escolas", false);

    private final String nome;
    private final boolean tempoReal;

    RecursoCore(String nome, boolean tempoReal) {
        this.nome = nome;
        this.tempoReal = tempoReal;
    }

    @Override
    public String nome() {
        return nome;
    }

    @Override
    public boolean tempoReal() {
        return tempoReal;
    }
}
