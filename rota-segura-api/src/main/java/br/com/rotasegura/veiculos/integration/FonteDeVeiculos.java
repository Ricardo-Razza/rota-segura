package br.com.rotasegura.veiculos.integration;

import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;

/**
 * Frota e última posição do rastreador, da PoC ({@link VeiculosDaPoc}) ou do CORE ({@link VeiculosDoCore}),
 * conforme {@code rota-segura.fonte.veiculos}.
 */
public interface FonteDeVeiculos {

    ResultadoCache<ColecaoPaginada<VeiculoDto>> listarTodos();

    /** Última posição (formato Traccar, velocidade em nós) e capacidade informada do veículo. */
    DadosVeiculoDto dados(long id);
}
