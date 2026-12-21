package br.com.ltgescolar.dispositivos.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;

/** Leitores faciais, lidos da API v1 do CORE ({@link DispositivosDoCore}). */
public interface FonteDeDispositivos {

    ResultadoCache<ColecaoPaginada<DispositivoFacialDto>> listarTodos();
}
