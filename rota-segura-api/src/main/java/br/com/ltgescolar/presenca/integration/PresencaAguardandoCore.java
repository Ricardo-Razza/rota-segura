package br.com.ltgescolar.presenca.integration;

import br.com.ltgescolar.shared.erro.RecursoNaoEncontradoException;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Presença enquanto a API v1 do CORE não devolve as leituras (Etapa 5,
 * ROTAS-23). Devolve nenhuma leitura, para as telas de cadastro (alunos, escolas, frota, leitores) funcionarem
 * com os dados do CORE; o que depende de presença mostra o aviso de "presença ainda não disponível"
 * ({@code GET /api/v1/sistema/recursos}). Sai quando o endpoint de presença do CORE existir.
 */
@Component
public class PresencaAguardandoCore implements FonteDePresenca {

    @Override
    public boolean disponivel() {
        return false;
    }

    @Override
    public ResultadoCache<ColecaoPaginada<PresencaDto>> listarTodas() {
        return new ResultadoCache<>(new ColecaoPaginada<>(List.of(), 0, false), Instant.now(), false);
    }

    @Override
    public ResultadoCache<PresencaDto> buscarPorId(long id) {
        throw new RecursoNaoEncontradoException("presença", id);
    }
}
