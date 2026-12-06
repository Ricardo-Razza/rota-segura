package br.com.rotasegura.shared.integration.core;

/**
 * De onde vem o token enviado ao CORE.
 * Etapa 1: token de serviço configurado ({@link TokenDeServicoCore}).
 * Etapa 2: o token do usuário logado, já validado pelo JWKS do CORE.
 */
public interface FornecedorDeTokenCore {

    /**
     * O token da chamada atual. Precisa ser obtido na thread da requisição: as atualizações de cache em segundo
     * plano reaproveitam o token capturado aqui.
     *
     * @throws CoreSemTokenException se não houver token disponível
     */
    TokenCore tokenAtual();
}
