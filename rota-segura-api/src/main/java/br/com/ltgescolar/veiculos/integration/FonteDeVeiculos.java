package br.com.ltgescolar.veiculos.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;

/**
 * Frota e última posição do rastreador, da PoC ({@link VeiculosDaPoc}) ou do CORE ({@link VeiculosDoCore}),
 * conforme {@code ltgescolar.fonte.veiculos}.
 */
public interface FonteDeVeiculos {

    ResultadoCache<ColecaoPaginada<VeiculoDto>> listarTodos();

    /** Última posição (formato Traccar, velocidade em nós) e capacidade informada do veículo. */
    DadosVeiculoDto dados(long id);
}
