package br.com.rotasegura.dashboard.integration;

import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.ClienteCore;
import br.com.rotasegura.shared.integration.core.RecursoCore;
import br.com.rotasegura.shared.integration.core.recurso.FrequenciaCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.IndicadoresDiaCoreDto;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

/**
 * Indicadores da API v1 do CORE ({@code /indicadores/dia} e {@code /indicadores/frequencia}). O CORE responde no
 * escopo do token de quem pede; o cache do {@link ClienteCore} é por token e caminho. Usado pelo dashboard quando a
 * presença vem do CORE ({@code rota-segura.fonte.presenca: core}).
 */
@Component
public class IndicadoresDoCore {

    /** Como o CORE agrupa {@code /indicadores/frequencia}. */
    public enum Agrupar { DIA, ESCOLA, TURMA }

    private static final ParameterizedTypeReference<ClienteCore.Envelope<IndicadoresDiaCoreDto>> DIA =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<ClienteCore.Envelope<List<FrequenciaCoreDto>>> FREQUENCIA =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteCore core;

    public IndicadoresDoCore(ClienteCore core) {
        this.core = core;
    }

    /** O dia por escola; {@code escolaId} nulo traz todas as escolas do escopo. */
    public ResultadoCache<IndicadoresDiaCoreDto> dia(LocalDate dia, Long escolaId) {
        return core.um(RecursoCore.INDICADORES, "/indicadores/dia?dia=" + dia + filtro("escola_id", escolaId), DIA);
    }

    /** Frequência consolidada no período (o CORE aceita até um ano). */
    public ResultadoCache<List<FrequenciaCoreDto>> frequencia(LocalDate inicio, LocalDate fim, Agrupar agrupar,
                                                              Long escolaId, Long turmaId) {
        // O caminho só leva datas, ids numéricos e o enum: nada de texto vindo de fora.
        String caminho = "/indicadores/frequencia?inicio=" + inicio + "&fim=" + fim
                + "&agrupar=" + agrupar.name().toLowerCase() + filtro("escola_id", escolaId) + filtro("turma_id", turmaId);
        return core.um(RecursoCore.INDICADORES, caminho, FREQUENCIA);
    }

    private static String filtro(String nome, Long valor) {
        return valor == null ? "" : "&" + nome + "=" + valor;
    }
}
