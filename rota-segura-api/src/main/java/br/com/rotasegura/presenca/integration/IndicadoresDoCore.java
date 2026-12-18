package br.com.rotasegura.presenca.integration;

import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.ClienteCore;
import br.com.rotasegura.shared.integration.core.PaginaCore;
import br.com.rotasegura.shared.integration.core.RecursoCore;
import br.com.rotasegura.shared.integration.core.recurso.FrequenciaCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.IndicadoresDiaCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.PresencaCoreDto;
import java.time.LocalDate;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

/**
 * Frequência da API v1 do CORE ({@code /indicadores/dia}, {@code /indicadores/frequencia} e {@code /frequencia}). O
 * CORE responde no escopo do token de quem pede; o cache do {@link ClienteCore} é por token e caminho. Usado pelo
 * dashboard e pela presença quando ela vem do CORE ({@code rota-segura.fonte.presenca: core}).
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
    private static final ParameterizedTypeReference<PaginaCore<PresencaCoreDto>> PRESENCAS =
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

    /** Os ausentes de um dia. O CORE só tem as linhas depois de fechar a frequência do dia. */
    public ResultadoCache<ColecaoPaginada<PresencaCoreDto>> ausentes(LocalDate dia, Long escolaId, Long turmaId) {
        return core.todas(RecursoCore.FREQUENCIA, "/frequencia?inicio=" + dia + "&fim=" + dia + "&situacao=ausente"
                + filtro("escola_id", escolaId) + filtro("turma_id", turmaId), PRESENCAS);
    }

    /** Todas as linhas (aluno e dia) do período, para o relatório de frequência por aluno. */
    public ResultadoCache<ColecaoPaginada<PresencaCoreDto>> doPeriodo(LocalDate inicio, LocalDate fim, Long escolaId,
                                                                     Long turmaId) {
        return core.todas(RecursoCore.FREQUENCIA, "/frequencia?inicio=" + inicio + "&fim=" + fim
                + filtro("escola_id", escolaId) + filtro("turma_id", turmaId), PRESENCAS);
    }

    private static String filtro(String nome, Long valor) {
        return valor == null ? "" : "&" + nome + "=" + valor;
    }
}
