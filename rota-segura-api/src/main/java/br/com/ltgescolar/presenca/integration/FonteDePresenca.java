package br.com.ltgescolar.presenca.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;

/**
 * Leituras faciais (presença) que alimentam a jornada. A API v1 do CORE ainda não devolve as leituras (Etapa 5,
 * ROTAS-23): por enquanto só existe {@link PresencaAguardandoCore}, que não tem nenhuma.
 */
public interface FonteDePresenca {

    /** Falso enquanto não há leituras: jornada, presença do dia e alertas de aluno mostram o aviso. */
    boolean disponivel();

    ResultadoCache<ColecaoPaginada<PresencaDto>> listarTodas();

    ResultadoCache<PresencaDto> buscarPorId(long id);
}
