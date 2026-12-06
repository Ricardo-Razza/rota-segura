package br.com.rotasegura.dispositivos.integration;

import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;

/**
 * Leitores faciais, da PoC ({@link DispositivosDaPoc}) ou do CORE ({@link DispositivosDoCore}), conforme
 * {@code rota-segura.fonte.dispositivos}.
 */
public interface FonteDeDispositivos {

    ResultadoCache<ColecaoPaginada<DispositivoFacialDto>> listarTodos();
}
