package br.com.rotasegura.alunos.integration;

import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;
import br.com.rotasegura.shared.integration.core.ClienteCore;
import br.com.rotasegura.shared.integration.core.PaginaCore;
import br.com.rotasegura.shared.integration.core.RecursoCore;
import br.com.rotasegura.shared.integration.core.dominio.DominiosDoCore;
import br.com.rotasegura.shared.integration.core.dominio.TurnoCore;
import br.com.rotasegura.shared.integration.core.recurso.AlunoCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.MatriculaCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.RefCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.TurmaCoreDto;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

/**
 * Alunos na API v1 do CORE ({@code GET /alunos}, {@code GET /alunos/{id}}), usada com
 * {@code rota-segura.fonte.alunos=core}. Converte para o formato do painel ({@link AlunoDto}); campos que só a PoC
 * tem ({@code endereco_informado_id}, {@code tipo_status_id}) ficam nulos.
 */
@Component
@ConditionalOnProperty(prefix = "rota-segura.fonte", name = "alunos", havingValue = "core")
public class AlunosDoCore implements FonteDeAlunos {

    static final String CAMINHO = "/alunos";
    private static final ParameterizedTypeReference<PaginaCore<AlunoCoreDto>> PAGINA =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<ClienteCore.Envelope<AlunoCoreDto>> UM =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteCore core;
    private final DominiosDoCore dominios;

    public AlunosDoCore(ClienteCore core, DominiosDoCore dominios) {
        this.core = core;
        this.dominios = dominios;
    }

    @Override
    public ResultadoCache<ColecaoPaginada<AlunoDto>> listarTodos() {
        ResultadoCache<ColecaoPaginada<AlunoCoreDto>> r = core.todas(RecursoCore.ALUNOS, CAMINHO, PAGINA);
        ColecaoPaginada<AlunoCoreDto> c = r.valor();
        List<AlunoDto> alunos = c.itens().stream().filter(Objects::nonNull).map(a -> paraPainel(a, a.fotoUrl())).toList();
        return new ResultadoCache<>(new ColecaoPaginada<>(alunos, c.paginasLidas(), c.truncada()), r.obtidoEm(),
                r.desatualizado());
    }

    /** Sempre lido na hora: o link da foto vence em minutos. Com o CORE fora, vai o último cadastro, sem a foto. */
    @Override
    public ResultadoCache<AlunoDto> buscarPorId(long id) {
        ResultadoCache<AlunoCoreDto> r = core.porIdNaHora(RecursoCore.ALUNOS, CAMINHO, id, UM);
        return new ResultadoCache<>(paraPainel(r.valor(), r.desatualizado() ? null : r.valor().fotoUrl()), r.obtidoEm(),
                r.desatualizado());
    }

    /** O CORE é a fonte oficial do cadastro: não há o que sincronizar. */
    @Override
    public int sincronizar() {
        throw new RequisicaoInvalidaException("Os alunos já ficam sempre atualizados: não é preciso sincronizar.", "sincronizacao_indisponivel");
    }

    private AlunoDto paraPainel(AlunoCoreDto a, String foto) {
        List<MatriculaCoreDto> matriculas = a.matriculas() != null ? a.matriculas()
                : a.matriculaVigente() != null ? List.of(a.matriculaVigente()) : List.of();
        return new AlunoDto(texto(a.id()), a.nome(), a.cpf(), a.dataNascimento(), null, null, foto,
                biometria(a), matriculas.stream().filter(m -> m != null && m.turma() != null)
                .map(this::matricula).toList(),
                a.responsaveis() == null ? null : a.responsaveis().stream()
                        .filter(r -> r != null && r.responsavelId() != null)
                        .map(r -> new AlunoDto.ResponsavelDoCadastro(r.responsavelId(), r.nome())).toList());
    }

    private MatriculaDto matricula(MatriculaCoreDto m) {
        TurmaCoreDto t = m.turma();
        return new MatriculaDto(texto(t.id()), t.descricao(), texto(t.anoLetivo()), nome(t.escola()), turno(t.turno()),
                t.serie(), t.situacao(), texto(t.escolaId() != null ? t.escolaId()
                        : t.escola() == null ? null : t.escola().id()));
    }

    /** "1" se a biometria já foi enviada a algum leitor; nulo quando o CORE não informou (lista). */
    private static String biometria(AlunoCoreDto a) {
        if (a.leitores() == null) {
            return null;
        }
        return a.leitores().stream().anyMatch(l -> l != null && Boolean.TRUE.equals(l.enviado())) ? "1" : "0";
    }

    /** Rótulo do turno como a PoC mostrava ("Matutino"); valor desconhecido vira pendência e fica sem turno. */
    private String turno(RefCoreDto turno) {
        if (turno == null) {
            return null;
        }
        return dominios.ler(TurnoCore.class, turno.nome())
                .map(t -> {
                    String v = t.valorNoCore();
                    return v.substring(0, 1).toUpperCase(Locale.ROOT) + v.substring(1);
                })
                .orElse(null);
    }

    private static String nome(RefCoreDto ref) {
        return ref == null ? null : ref.nome();
    }

    private static String texto(Number n) {
        return n == null ? null : String.valueOf(n);
    }
}
