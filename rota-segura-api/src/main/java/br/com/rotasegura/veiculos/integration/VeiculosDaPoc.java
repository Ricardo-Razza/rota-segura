package br.com.rotasegura.veiculos.integration;

import br.com.rotasegura.shared.integration.ClienteApiExterna;
import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.PaginaApi;
import br.com.rotasegura.shared.integration.Recurso;
import br.com.rotasegura.shared.integration.ResultadoCache;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Veículos na API da PoC (somente GET), usada com rota-segura.fonte.veiculos=poc. */
@Component
@ConditionalOnProperty(prefix = "rota-segura.fonte", name = "veiculos", havingValue = "poc", matchIfMissing = true)
public class VeiculosDaPoc implements FonteDeVeiculos {

    static final String CAMINHO = "/api/veiculos";
    private static final ParameterizedTypeReference<PaginaApi<VeiculoDto>> PAGINA =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteApiExterna api;

    public VeiculosDaPoc(ClienteApiExterna api) {
        this.api = api;
    }

    public ResultadoCache<PaginaApi<VeiculoDto>> listarPagina(int pagina) {
        return api.pagina(Recurso.VEICULOS, CAMINHO, pagina, PAGINA);
    }

    @Override
    public ResultadoCache<ColecaoPaginada<VeiculoDto>> listarTodos() {
        return api.todas(Recurso.VEICULOS, CAMINHO, PAGINA);
    }

    /**
     * Dados do veículo com a última posição do rastreador ({@code GET /api/veiculos/{id}/dados}), sem cache.
     * {@code /api/veiculos/{id}/localizacao} não é usada: hoje devolve erro do rastreador no próprio ERP.
     */
    @Override
    public DadosVeiculoDto dados(long id) {
        return api.subrota(Recurso.RASTREAMENTO, CAMINHO, id, "/dados", DadosVeiculoDto.class);
    }
}
