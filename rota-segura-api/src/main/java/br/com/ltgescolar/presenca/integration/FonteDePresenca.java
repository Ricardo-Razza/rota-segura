package br.com.ltgescolar.presenca.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;

/**
 * Leituras faciais (presença), conforme {@code ltgescolar.fonte.presenca}. Só existe a da PoC
 * ({@link PresencaDaPoc}): a presença ainda não existe na API v1 do CORE (Etapa 5, ROTAS-23).
 */
public interface FonteDePresenca {

    ResultadoCache<ColecaoPaginada<PresencaDto>> listarTodas();

    ResultadoCache<PresencaDto> buscarPorId(long id);
}
