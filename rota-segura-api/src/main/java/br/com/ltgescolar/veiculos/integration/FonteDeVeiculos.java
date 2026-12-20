package br.com.ltgescolar.veiculos.integration;

import br.com.ltgescolar.shared.erro.RecursoNaoEncontradoException;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Frota e última posição do rastreador, da PoC ({@link VeiculosDaPoc}) ou do CORE ({@link VeiculosDoCore}),
 * conforme {@code ltgescolar.fonte.veiculos}.
 */
public interface FonteDeVeiculos {

    ResultadoCache<ColecaoPaginada<VeiculoDto>> listarTodos();

    /** Última posição (formato Traccar, velocidade em nós) e capacidade informada do veículo. */
    DadosVeiculoDto dados(long id);

    /** Viagens do rastreador entre {@code inicio} e {@code fim}. A PoC não tem esse dado. */
    default ResultadoCache<List<ViagemDto>> viagens(long id, OffsetDateTime inicio, OffsetDateTime fim) {
        throw new RecursoNaoEncontradoException("As viagens ainda não estão disponíveis.", "viagens_indisponiveis");
    }
}
