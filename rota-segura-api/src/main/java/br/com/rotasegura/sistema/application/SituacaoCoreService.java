package br.com.rotasegura.sistema.application;

import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.ClienteCore;
import br.com.rotasegura.shared.integration.core.RecursoCore;
import br.com.rotasegura.shared.integration.core.recurso.SituacaoCoreDto;
import java.time.Instant;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;

/**
 * Situação da API v1 do CORE, lida pela rota pública {@code GET /situacao}. Primeira tela ligada no CORE: prova de
 * ponta a ponta do cliente, do cache e do formato de erro. Com o CORE fora do ar, vale o último valor bom (marcado
 * como desatualizado); sem ele, a chamada falha com 503 ({@code fonte_indisponivel}).
 */
@Service
public class SituacaoCoreService {

    private static final ParameterizedTypeReference<ClienteCore.Envelope<SituacaoCoreDto>> TIPO =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteCore core;

    public SituacaoCoreService(ClienteCore core) {
        this.core = core;
    }

    public SituacaoDoCore situacao() {
        ResultadoCache<SituacaoCoreDto> r = core.publica(RecursoCore.SITUACAO, "/situacao", TIPO);
        SituacaoCoreDto s = r.valor();
        if (s == null) {
            return new SituacaoDoCore(null, null, null, null, r.obtidoEm(), r.desatualizado());
        }
        return new SituacaoDoCore(s.sistema(), s.versao(), s.ambiente(), s.dataHora(), r.obtidoEm(),
                r.desatualizado());
    }

    /**
     * @param dataHora      hora do CORE na resposta (ISO 8601 com fuso)
     * @param obtidoEm      quando o painel leu do CORE
     * @param desatualizado o CORE não respondeu agora; é o último valor bom
     */
    public record SituacaoDoCore(String sistema, String versao, String ambiente, String dataHora, Instant obtidoEm,
                                 boolean desatualizado) {
    }
}
