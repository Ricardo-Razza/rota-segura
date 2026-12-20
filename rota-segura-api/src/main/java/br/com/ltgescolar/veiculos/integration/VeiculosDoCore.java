package br.com.ltgescolar.veiculos.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.Conversoes;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import br.com.ltgescolar.shared.integration.core.ClienteCore;
import br.com.ltgescolar.shared.integration.core.PaginaCore;
import br.com.ltgescolar.shared.integration.core.RecursoCore;
import br.com.ltgescolar.shared.integration.core.recurso.PosicaoCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.VeiculoCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.ViagemCoreDto;
import br.com.ltgescolar.veiculos.integration.DadosVeiculoDto.Atributos;
import br.com.ltgescolar.veiculos.integration.DadosVeiculoDto.CadastroDto;
import br.com.ltgescolar.veiculos.integration.DadosVeiculoDto.LocalizacaoDto;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

/**
 * Veículos na API v1 do CORE ({@code GET /veiculos}, {@code /veiculos/{id}/posicao} e {@code .../viagens}), usada com
 * {@code ltgescolar.fonte.veiculos=core}. Converte para o formato do painel: a posição vira o bloco
 * {@code localizacao} no formato Traccar da PoC (velocidade em nós) e a capacidade vem do cadastro.
 * Veículo inativo no CORE fica de fora da frota.
 */
@Component
@ConditionalOnProperty(prefix = "ltgescolar.fonte", name = "veiculos", havingValue = "core")
public class VeiculosDoCore implements FonteDeVeiculos {

    static final String CAMINHO = "/veiculos";
    static final double KMH_POR_NO = 1.852;
    private static final ParameterizedTypeReference<PaginaCore<VeiculoCoreDto>> PAGINA =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<ClienteCore.Envelope<PosicaoCoreDto>> POSICAO =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<ClienteCore.Envelope<List<ViagemCoreDto>>> VIAGENS =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteCore core;

    public VeiculosDoCore(ClienteCore core) {
        this.core = core;
    }

    @Override
    public ResultadoCache<ColecaoPaginada<VeiculoDto>> listarTodos() {
        ResultadoCache<ColecaoPaginada<VeiculoCoreDto>> r = cadastro();
        ColecaoPaginada<VeiculoCoreDto> c = r.valor();
        List<VeiculoDto> veiculos = c.itens().stream()
                .filter(v -> v != null && !Boolean.FALSE.equals(v.ativo()))
                .map(VeiculosDoCore::paraPainel)
                .toList();
        return new ResultadoCache<>(new ColecaoPaginada<>(veiculos, c.paginasLidas(), c.truncada()), r.obtidoEm(),
                r.desatualizado());
    }

    @Override
    public DadosVeiculoDto dados(long id) {
        PosicaoCoreDto resposta = core.um(RecursoCore.POSICAO, CAMINHO + "/" + id + "/posicao", POSICAO).valor();
        return new DadosVeiculoDto(localizacao(resposta), capacidade(id), null);
    }

    @Override
    public ResultadoCache<List<ViagemDto>> viagens(long id, OffsetDateTime inicio, OffsetDateTime fim) {
        String caminho = CAMINHO + "/" + id + "/viagens?inicio=" + DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(inicio)
                + "&fim=" + DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(fim);
        ResultadoCache<List<ViagemCoreDto>> r = core.um(RecursoCore.VIAGENS, caminho, VIAGENS);
        return new ResultadoCache<>(r.valor().stream().filter(Objects::nonNull).map(VeiculosDoCore::viagem).toList(),
                r.obtidoEm(), r.desatualizado());
    }

    static ViagemDto viagem(ViagemCoreDto v) {
        // Há rastreador que não manda a máxima e o CORE devolve 0: menor que a média é impossível, fica sem valor.
        boolean semMaxima = v.velocidadeMaximaKmh() != null && v.velocidadeMediaKmh() != null
                && v.velocidadeMaximaKmh() < v.velocidadeMediaKmh();
        return new ViagemDto(instante(v.inicio()), instante(v.fim()), v.duracaoSegundos(), v.distanciaMetros(),
                v.velocidadeMediaKmh(), semMaxima ? null : v.velocidadeMaximaKmh());
    }

    private static Instant instante(String texto) {
        LocalDateTime utc = Conversoes.paraDataHora(texto, ZoneOffset.UTC);
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
    }

    static VeiculoDto paraPainel(VeiculoCoreDto v) {
        return new VeiculoDto(v.id() == null ? null : String.valueOf(v.id()), v.placa(), v.marca(), v.modelo(),
                v.rastreador(), null, v.cor(), v.prefixo());
    }

    /** Nulo quando o CORE não tem posição (sem rastreador, sem sinal ainda): o painel trata como "sem posição". */
    static LocalizacaoDto localizacao(PosicaoCoreDto resposta) {
        PosicaoCoreDto.Posicao p = resposta == null ? null : resposta.posicao();
        if (p == null) {
            return null;
        }
        Double nos = p.velocidadeKmh() == null ? null : p.velocidadeKmh() / KMH_POR_NO;
        Double direcao = p.direcaoGraus() == null ? null : p.direcaoGraus().doubleValue();
        return new LocalizacaoDto(p.latitude(), p.longitude(), nos, direcao, p.dataHora(), p.valida(),
                new Atributos(p.emMovimento()));
    }

    /** Capacidade do cadastro (lista em cache), para não fazer uma chamada a mais a cada posição. */
    private CadastroDto capacidade(long id) {
        try {
            return cadastro().valor().itens().stream()
                    .filter(v -> v != null && Objects.equals(v.id(), id) && v.capacidade() != null)
                    .findFirst()
                    .map(v -> new CadastroDto(String.valueOf(v.capacidade())))
                    .orElse(null);
        } catch (RuntimeException e) {
            // Sem o cadastro a posição continua valendo; a capacidade só fica "não informada".
            return null;
        }
    }

    private ResultadoCache<ColecaoPaginada<VeiculoCoreDto>> cadastro() {
        return core.todas(RecursoCore.VEICULOS, CAMINHO, PAGINA);
    }
}
