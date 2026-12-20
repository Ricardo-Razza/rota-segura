package br.com.ltgescolar.dispositivos.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;

/**
 * Leitores faciais, da PoC ({@link DispositivosDaPoc}) ou do CORE ({@link DispositivosDoCore}), conforme
 * {@code ltgescolar.fonte.dispositivos}.
 */
public interface FonteDeDispositivos {

    ResultadoCache<ColecaoPaginada<DispositivoFacialDto>> listarTodos();
}
