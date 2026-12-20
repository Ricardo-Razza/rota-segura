package br.com.ltgescolar.dispositivos.integration;

import br.com.ltgescolar.shared.integration.ClienteApiExterna;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.PaginaApi;
import br.com.ltgescolar.shared.integration.Recurso;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Leitores faciais na API da PoC (somente GET), usada com ltgescolar.fonte.dispositivos=poc. */
@Component
@ConditionalOnProperty(prefix = "ltgescolar.fonte", name = "dispositivos", havingValue = "poc", matchIfMissing = true)
public class DispositivosDaPoc implements FonteDeDispositivos {

    static final String CAMINHO = "/api/dispositivos_faciais";
    private static final ParameterizedTypeReference<PaginaApi<DispositivoFacialDto>> PAGINA =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteApiExterna api;

    public DispositivosDaPoc(ClienteApiExterna api) {
        this.api = api;
    }

    public ResultadoCache<PaginaApi<DispositivoFacialDto>> listarPagina(int pagina) {
        return api.pagina(Recurso.DISPOSITIVOS, CAMINHO, pagina, PAGINA);
    }

    @Override
    public ResultadoCache<ColecaoPaginada<DispositivoFacialDto>> listarTodos() {
        return api.todas(Recurso.DISPOSITIVOS, CAMINHO, PAGINA);
    }

    public ResultadoCache<DispositivoFacialDto> buscarPorId(long id) {
        return api.porId(Recurso.DISPOSITIVOS, CAMINHO, id, DispositivoFacialDto.class);
    }
}
