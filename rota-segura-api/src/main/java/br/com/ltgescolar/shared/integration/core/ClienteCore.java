package br.com.ltgescolar.shared.integration.core;

import br.com.ltgescolar.shared.erro.RecursoNaoEncontradoException;
import br.com.ltgescolar.shared.integration.ChamadaResiliente;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Cliente da API v1 do CORE: lista paginada, coleção completa, busca por id e rotas públicas.
 * <p>
 * Cada chamada leva o token do {@link FornecedorDeTokenCore}. O cache é separado por identidade, porque o CORE
 * responde conforme as permissões e escolas de quem chama. Retry, circuit breaker e "último valor bom" vêm do
 * {@link ChamadaResiliente}, como no cliente da PoC.
 * <p>
 * Erros 4xx do CORE (401, 403, 404, 409, 422, 429) viram as exceções do painel pelo {@link TradutorDeErrosCore},
 * sem retry e sem cair no "último valor bom".
 */
@Component
public class ClienteCore {

    private final RestClient restClient;
    private final ChamadaResiliente chamada;
    private final FornecedorDeTokenCore tokens;
    private final ClienteCoreProperties props;

    public ClienteCore(RestClient coreRestClient, ChamadaResiliente chamada, FornecedorDeTokenCore tokens,
                       ClienteCoreProperties props) {
        this.restClient = coreRestClient;
        this.chamada = chamada;
        this.tokens = tokens;
        this.props = props;
    }

    /** Uma página da lista (a primeira é 1). */
    public <T> ResultadoCache<PaginaCore<T>> pagina(RecursoCore recurso, String caminho, int pagina,
                                                    ParameterizedTypeReference<PaginaCore<T>> tipo) {
        TokenCore token = tokens.tokenAtual();
        return chamada.comCache(recurso, chave(token, caminho + "?page=" + pagina),
                () -> chamada.protegida(recurso, () -> getPagina(recurso, token, caminho, pagina, tipo)));
    }

    /** Todas as páginas da lista, até o limite configurado. */
    public <T> ResultadoCache<ColecaoPaginada<T>> todas(RecursoCore recurso, String caminho,
                                                        ParameterizedTypeReference<PaginaCore<T>> tipo) {
        TokenCore token = tokens.tokenAtual();
        return chamada.comCache(recurso, chave(token, caminho + "#todas"), () -> {
            List<T> itens = new ArrayList<>();
            int pagina = 1;
            PaginaCore<T> atual;
            do {
                int numero = pagina;
                atual = chamada.protegida(recurso, () -> getPagina(recurso, token, caminho, numero, tipo));
                itens.addAll(atual.data());
                pagina++;
            } while (atual.temProxima() && pagina <= props.maxPaginas());
            return new ColecaoPaginada<>(itens, pagina - 1, atual.temProxima());
        });
    }

    /** Um registro pelo id, desembrulhando o {@code {"data": ...}} do CORE. */
    public <T> ResultadoCache<T> porId(RecursoCore recurso, String caminho, long id,
                                       ParameterizedTypeReference<Envelope<T>> tipo) {
        TokenCore token = tokens.tokenAtual();
        return chamada.comCache(recurso, chave(token, caminho + "/" + id), buscaPorId(recurso, token, caminho, id, tipo));
    }

    /** Como {@link #porId}, mas sempre lido na hora: para registro com link temporário, que venceria no cache. */
    public <T> ResultadoCache<T> porIdNaHora(RecursoCore recurso, String caminho, long id,
                                             ParameterizedTypeReference<Envelope<T>> tipo) {
        TokenCore token = tokens.tokenAtual();
        return chamada.semEsperarOCache(recurso, chave(token, caminho + "/" + id),
                buscaPorId(recurso, token, caminho, id, tipo));
    }

    private <T> Supplier<T> buscaPorId(RecursoCore recurso, TokenCore token, String caminho, long id,
                                       ParameterizedTypeReference<Envelope<T>> tipo) {
        return () -> chamada.protegida(recurso, () -> {
            Envelope<T> corpo = traduzindoErros(recurso, token.servico(), () -> restClient.get()
                    .uri(caminho + "/{id}", id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token.valor())
                    .retrieve().body(tipo));
            if (corpo == null || corpo.data() == null) {
                throw new RecursoNaoEncontradoException(recurso.nome(), id);
            }
            return corpo.data();
        });
    }

    /** Rota pública do CORE (sem token), ex.: {@code /situacao}. Cache único para todos. */
    /**
     * Um objeto num caminho completo (ex.: {@code /veiculos/7/posicao}), com o token da chamada.
     * O caminho é montado pelo adaptador a partir de ids numéricos, nunca de texto vindo de fora.
     */
    public <T> ResultadoCache<T> um(RecursoCore recurso, String caminho, ParameterizedTypeReference<Envelope<T>> tipo) {
        TokenCore token = tokens.tokenAtual();
        return chamada.comCache(recurso, chave(token, caminho), () -> chamada.protegida(recurso, () -> {
            Envelope<T> corpo = traduzindoErros(recurso, token.servico(), () -> restClient.get()
                    .uri(caminho)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token.valor())
                    .retrieve().body(tipo));
            if (corpo == null || corpo.data() == null) {
                throw new RecursoNaoEncontradoException("Registro não encontrado.", "nao_encontrado");
            }
            return corpo.data();
        }));
    }

    public <T> ResultadoCache<T> publica(RecursoCore recurso, String caminho,
                                         ParameterizedTypeReference<Envelope<T>> tipo) {
        return chamada.comCache(recurso, "publico|" + caminho, () -> chamada.protegida(recurso, () -> {
            Envelope<T> corpo = traduzindoErros(recurso, true, () -> restClient.get().uri(caminho).retrieve().body(tipo));
            return corpo == null ? null : corpo.data();
        }));
    }

    private <T> PaginaCore<T> getPagina(RecursoCore recurso, TokenCore token, String caminho, int pagina,
                                        ParameterizedTypeReference<PaginaCore<T>> tipo) {
        PaginaCore<T> corpo = traduzindoErros(recurso, token.servico(), () -> restClient.get()
                .uri(caminho + (caminho.contains("?") ? "&" : "?") + "page=" + pagina + "&per_page=" + props.porPagina())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token.valor())
                .retrieve()
                .body(tipo));
        return corpo == null ? new PaginaCore<>(List.of(), null) : corpo;
    }

    /** Executa a chamada HTTP convertendo os 4xx do CORE nas exceções do painel. 5xx e timeout seguem para o retry. */
    private static <T> T traduzindoErros(RecursoCore recurso, boolean tokenDeServico, Supplier<T> chamadaHttp) {
        try {
            return chamadaHttp.get();
        } catch (HttpClientErrorException e) {
            throw TradutorDeErrosCore.traduzir(e, recurso, tokenDeServico);
        }
    }

    private static String chave(TokenCore token, String resto) {
        return token.identidade() + '|' + resto;
    }

    /** Envelope de registro único do CORE: {@code {"data": {...}}}. */
    public record Envelope<T>(T data) {
    }
}
