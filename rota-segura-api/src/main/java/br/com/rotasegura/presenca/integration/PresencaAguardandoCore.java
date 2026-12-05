package br.com.rotasegura.presenca.integration;

import br.com.rotasegura.shared.erro.RecursoNaoEncontradoException;
import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Presença com {@code rota-segura.fonte.presenca=core}: a API v1 do CORE ainda não tem as leituras (Etapa 5,
 * ROTAS-23). Devolve nenhuma leitura, para as telas de cadastro (alunos, escolas, frota, leitores) funcionarem
 * com os dados do CORE; o que depende de presença mostra o aviso de "presença ainda não disponível"
 * ({@code GET /api/v1/sistema/recursos}). Sai quando o endpoint de presença do CORE existir.
 */
@Component
@ConditionalOnProperty(prefix = "rota-segura.fonte", name = "presenca", havingValue = "core")
public class PresencaAguardandoCore implements FonteDePresenca {

    @Override
    public ResultadoCache<ColecaoPaginada<PresencaDto>> listarTodas() {
        return new ResultadoCache<>(new ColecaoPaginada<>(List.of(), 0, false), Instant.now(), false);
    }

    @Override
    public ResultadoCache<PresencaDto> buscarPorId(long id) {
        throw new RecursoNaoEncontradoException("presença", id);
    }
}
