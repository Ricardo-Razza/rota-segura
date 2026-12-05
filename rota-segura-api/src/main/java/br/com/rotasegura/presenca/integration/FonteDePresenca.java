package br.com.rotasegura.presenca.integration;

import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;

/**
 * Leituras faciais (presença), conforme {@code rota-segura.fonte.presenca}. Só existe a da PoC
 * ({@link PresencaDaPoc}): a presença ainda não existe na API v1 do CORE (Etapa 5, ROTAS-23).
 */
public interface FonteDePresenca {

    ResultadoCache<ColecaoPaginada<PresencaDto>> listarTodas();

    ResultadoCache<PresencaDto> buscarPorId(long id);
}
