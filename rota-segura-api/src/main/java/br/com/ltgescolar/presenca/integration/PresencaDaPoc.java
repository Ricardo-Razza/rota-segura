package br.com.ltgescolar.presenca.integration;

import br.com.ltgescolar.shared.integration.ClienteApiExterna;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.PaginaApi;
import br.com.ltgescolar.shared.integration.Recurso;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Leituras de presença na API da PoC (somente GET), usada com ltgescolar.fonte.presenca=poc.
 * As rotas {@code dados}, {@code kpis} e {@code obter-notificacoes} não têm resposta documentada
 * no contrato e ficam de fora até o formato ser confirmado.
 */
@Component
@ConditionalOnProperty(prefix = "ltgescolar.fonte", name = "presenca", havingValue = "poc", matchIfMissing = true)
public class PresencaDaPoc implements FonteDePresenca {

    static final String CAMINHO = "/api/presenca_escolar";
    private static final ParameterizedTypeReference<PaginaApi<PresencaDto>> PAGINA =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteApiExterna api;

    public PresencaDaPoc(ClienteApiExterna api) {
        this.api = api;
    }

    public ResultadoCache<PaginaApi<PresencaDto>> listarPagina(int pagina) {
        return api.pagina(Recurso.PRESENCA, CAMINHO, pagina, PAGINA);
    }

    @Override
    public ResultadoCache<ColecaoPaginada<PresencaDto>> listarTodas() {
        // As leituras novas entram no fim: só as últimas páginas são relidas a cada ciclo.
        return api.todasIncremental(Recurso.PRESENCA, CAMINHO, PAGINA);
    }

    @Override
    public ResultadoCache<PresencaDto> buscarPorId(long id) {
        return api.porId(Recurso.PRESENCA, CAMINHO, id, PresencaDto.class);
    }
}
