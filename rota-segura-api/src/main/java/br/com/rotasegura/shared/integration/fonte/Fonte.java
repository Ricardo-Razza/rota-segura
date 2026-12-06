package br.com.rotasegura.shared.integration.fonte;

/** De onde uma feature lê os dados durante a transição (ver {@link FontesDeDadosProperties}). */
public enum Fonte {
    /** API da PoC (somente GET). */
    POC,
    /** API v1 do CORE. */
    CORE
}
