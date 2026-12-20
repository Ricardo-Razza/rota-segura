package br.com.ltgescolar.shared.integration.core;

import br.com.ltgescolar.shared.integration.RecursoProtegido;

/**
 * Recursos da API v1 do CORE. Cada um tem circuit breaker, retry e cache próprios, separados dos da PoC
 * (os nomes começam com {@code core-}). Novos recursos entram junto com o card que os usa.
 */
public enum RecursoCore implements RecursoProtegido {
    /** {@code GET /situacao}: rota pública que confirma que o CORE está no ar. */
    SITUACAO("core-situacao", true),
    ESCOLAS("core-escolas", false),
    ALUNOS("core-alunos", false),
    VEICULOS("core-veiculos", false),
    LEITORES("core-leitores", false),
    /** {@code GET /escolas/{id}/calendario}: dias do ano letivo de cada escola. */
    CALENDARIO("core-calendario", false),
    /** {@code GET /indicadores/dia} e {@code /indicadores/frequencia}: números do dashboard e da presença, cache curto. */
    INDICADORES("core-indicadores", true),
    /** {@code GET /frequencia}: a situação de cada aluno nos dias que o CORE já fechou. */
    FREQUENCIA("core-frequencia", true),
    /** {@code GET /veiculos/{id}/posicao}: última posição do rastreador, consultada a cada poucos segundos. */
    POSICAO("core-posicao", true),
    /** {@code GET /veiculos/{id}/viagens}: viagens do período, calculadas pelo CORE com o rastreador. */
    VIAGENS("core-viagens", true);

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
