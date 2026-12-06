package br.com.rotasegura.dispositivos.integration;

import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.ClienteCore;
import br.com.rotasegura.shared.integration.core.PaginaCore;
import br.com.rotasegura.shared.integration.core.RecursoCore;
import br.com.rotasegura.shared.integration.core.dominio.DominiosDoCore;
import br.com.rotasegura.shared.integration.core.dominio.TipoLeitorCore;
import br.com.rotasegura.shared.integration.core.recurso.EscolaCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.LeitorCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.VeiculoCoreDto;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

/**
 * Leitores faciais na API v1 do CORE ({@code GET /leitores}), usada com {@code rota-segura.fonte.dispositivos=core}.
 * Converte para o formato do painel ({@link DispositivoFacialDto}):
 * <ul>
 *   <li>o tipo ({@code veicular}/{@code escolar}) vai em {@code tipoDeUsoDispositivoId}; as listas
 *   {@code rota-segura.jornada.tipos-leitor} já classificam esses valores. Tipo desconhecido vira pendência de
 *   configuração e o leitor é ignorado;</li>
 *   <li>coordenadas da escola vêm de {@code GET /escolas} e prefixo e rastreador do veículo de {@code GET /veiculos}
 *   (listas em cache). Se uma delas falhar, o leitor segue sem esses complementos.</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(prefix = "rota-segura.fonte", name = "dispositivos", havingValue = "core")
public class DispositivosDoCore implements FonteDeDispositivos {

    private static final ParameterizedTypeReference<PaginaCore<LeitorCoreDto>> LEITORES =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<PaginaCore<EscolaCoreDto>> ESCOLAS =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<PaginaCore<VeiculoCoreDto>> VEICULOS =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteCore core;
    private final DominiosDoCore dominios;

    public DispositivosDoCore(ClienteCore core, DominiosDoCore dominios) {
        this.core = core;
        this.dominios = dominios;
    }

    @Override
    public ResultadoCache<ColecaoPaginada<DispositivoFacialDto>> listarTodos() {
        ResultadoCache<ColecaoPaginada<LeitorCoreDto>> r = core.todas(RecursoCore.LEITORES, "/leitores", LEITORES);
        Map<Long, EscolaCoreDto> escolas = porId(RecursoCore.ESCOLAS, "/escolas", ESCOLAS, EscolaCoreDto::id);
        Map<Long, VeiculoCoreDto> veiculos = porId(RecursoCore.VEICULOS, "/veiculos", VEICULOS, VeiculoCoreDto::id);
        List<DispositivoFacialDto> leitores = new ArrayList<>();
        for (LeitorCoreDto leitor : r.valor().itens()) {
            if (leitor != null) {
                paraPainel(leitor, escolas, veiculos).ifPresent(leitores::add);
            }
        }
        ColecaoPaginada<LeitorCoreDto> c = r.valor();
        return new ResultadoCache<>(new ColecaoPaginada<>(leitores, c.paginasLidas(), c.truncada()), r.obtidoEm(),
                r.desatualizado());
    }

    Optional<DispositivoFacialDto> paraPainel(LeitorCoreDto l, Map<Long, EscolaCoreDto> escolas,
                                              Map<Long, VeiculoCoreDto> veiculos) {
        return dominios.ler(TipoLeitorCore.class, l.tipo()).map(tipo -> {
            Long escolaId = l.escola() == null ? null : l.escola().id();
            EscolaCoreDto escola = escolaId == null ? null : escolas.get(escolaId);
            VeiculoCoreDto veiculo = l.veiculoId() == null ? null : veiculos.get(l.veiculoId());
            return new DispositivoFacialDto(texto(l.id()), l.descricao(), texto(l.veiculoId()), l.mac(),
                    veiculo == null ? null : veiculo.prefixo(), veiculo == null ? null : veiculo.rastreador(),
                    tipo.valorNoCore(), tipo == TipoLeitorCore.VEICULAR ? "Veicular" : "Escolar",
                    escola == null ? null : texto(escola.latitude()), escola == null ? null : texto(escola.longitude()),
                    texto(escolaId));
        });
    }

    /** Lista complementar indexada por id; vazia se o CORE não responder (o leitor ainda é útil sem ela). */
    private <T> Map<Long, T> porId(RecursoCore recurso, String caminho, ParameterizedTypeReference<PaginaCore<T>> tipo,
                                   Function<T, Long> id) {
        Map<Long, T> mapa = new HashMap<>();
        try {
            for (T item : core.todas(recurso, caminho, tipo).valor().itens()) {
                if (item != null && id.apply(item) != null) {
                    mapa.put(id.apply(item), item);
                }
            }
        } catch (RuntimeException e) {
            return Map.of();
        }
        return mapa;
    }

    private static String texto(Object valor) {
        return valor == null ? null : String.valueOf(valor);
    }
}
