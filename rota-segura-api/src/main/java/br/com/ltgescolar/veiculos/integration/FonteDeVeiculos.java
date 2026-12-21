package br.com.ltgescolar.veiculos.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import java.time.OffsetDateTime;
import java.util.List;

/** Frota, última posição e viagens do rastreador, lidas da API v1 do CORE ({@link VeiculosDoCore}). */
public interface FonteDeVeiculos {

    ResultadoCache<ColecaoPaginada<VeiculoDto>> listarTodos();

    /** Última posição (formato Traccar, velocidade em nós) e capacidade informada do veículo. */
    DadosVeiculoDto dados(long id);

    /** Viagens do rastreador entre {@code inicio} e {@code fim}. */
    ResultadoCache<List<ViagemDto>> viagens(long id, OffsetDateTime inicio, OffsetDateTime fim);
}
