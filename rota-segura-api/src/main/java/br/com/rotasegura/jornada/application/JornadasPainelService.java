package br.com.rotasegura.jornada.application;

import br.com.rotasegura.alunos.application.AlunoResumo;
import br.com.rotasegura.alunos.application.CatalogoAlunosService;
import br.com.rotasegura.alunos.application.FiltroAlunos;
import br.com.rotasegura.auth.application.EscopoService;
import br.com.rotasegura.auth.domain.Escopo;
import br.com.rotasegura.jornada.application.LeiturasDaApi.Vinculo;
import br.com.rotasegura.jornada.application.VisaoDoDiaService.Linha;
import br.com.rotasegura.jornada.application.VisaoDoDiaService.VisaoDoDia;
import br.com.rotasegura.jornada.domain.EstadoJornada;
import br.com.rotasegura.jornada.domain.JornadaDoDia;
import br.com.rotasegura.jornada.domain.JornadaDoDia.LeiturasIgnoradas;
import br.com.rotasegura.jornada.domain.JornadaDoDia.PresencaFechada;
import br.com.rotasegura.presenca.application.CalendarioLetivo;
import br.com.rotasegura.presenca.integration.IndicadoresDoCore;
import br.com.rotasegura.shared.application.Pagina;
import br.com.rotasegura.shared.application.Periodo;
import br.com.rotasegura.shared.erro.AcessoNegadoException;
import br.com.rotasegura.shared.integration.Conversoes;
import br.com.rotasegura.shared.integration.core.dominio.DominiosDoCore;
import br.com.rotasegura.shared.integration.core.dominio.SituacaoPresencaCore;
import br.com.rotasegura.shared.integration.core.recurso.PresencaCoreDto;
import br.com.rotasegura.shared.integration.fonte.FontesDeDadosProperties;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

/** Casos de uso da tela Jornada: o quadro do dia e o histórico de um aluno. */
@Service
public class JornadasPainelService {

    /** Período máximo do histórico de jornadas de um aluno. */
    public static final int MAXIMO_DIAS_HISTORICO = 31;

    private final JornadaService jornadas;
    private final VisaoDoDiaService visao;
    private final LeiturasDaApi leiturasDaApi;
    private final EscopoService escopo;
    private final CalendarioLetivo calendario;
    private final FontesDeDadosProperties fontes;
    private final IndicadoresDoCore indicadores;
    private final DominiosDoCore dominios;
    private final CatalogoAlunosService catalogo;

    public JornadasPainelService(JornadaService jornadas, VisaoDoDiaService visao, LeiturasDaApi leiturasDaApi,
                                 EscopoService escopo, CalendarioLetivo calendario, FontesDeDadosProperties fontes,
                                 IndicadoresDoCore indicadores, DominiosDoCore dominios,
                                 CatalogoAlunosService catalogo) {
        this.jornadas = jornadas;
        this.visao = visao;
        this.leiturasDaApi = leiturasDaApi;
        this.escopo = escopo;
        this.calendario = calendario;
        this.fontes = fontes;
        this.indicadores = indicadores;
        this.dominios = dominios;
        this.catalogo = catalogo;
    }

    /** Quadro do dia: jornadas filtradas e paginadas, com o total por estado (antes da paginação). */
    public QuadroDoDia doDia(LocalDate data, FiltroAlunos filtro, Long veiculoId, Integer pagina, Integer tamanho) {
        Escopo atual = escopo.atual();
        if (filtro.escolaId() != null) {
            escopo.exigirEscola(filtro.escolaId());
        }
        if (veiculoId != null) {
            escopo.exigirVeiculo(veiculoId);
        }
        LocalDate dia = data != null ? data : jornadas.hoje();
        VisaoDoDia doDia = visao.montar(dia, filtro, atual, jornadas.carregarBase());
        List<Linha> linhas = doDia.linhas().stream()
                .filter(l -> veiculoId == null || veiculoId.equals(l.aluno().veiculoId()))
                .toList();

        Map<EstadoJornada, Long> porEstado = new EnumMap<>(EstadoJornada.class);
        for (EstadoJornada estado : EstadoJornada.values()) {
            porEstado.put(estado, 0L);
        }
        linhas.forEach(l -> porEstado.merge(l.jornada().estado(), 1L, Long::sum));

        ResumoJornadas resumo = doDia.resumo();
        return new QuadroDoDia(dia, resumo.avaliadoEm(), porEstado, Pagina.de(linhas, pagina, tamanho),
                resumo.descartes(), resumo.desatualizado(), resumo.incompleto());
    }

    /**
     * Jornadas de um aluno nos dias letivos do período, respeitando o escopo pelo vínculo mais recente do
     * aluno. Fim de semana, feriado e recesso só aparecem se houve leitura (reposição), para não virarem falta.
     */
    public List<JornadaDoDia> doAluno(long alunoId, LocalDate inicio, LocalDate fim) {
        LocalDate hoje = jornadas.hoje();
        Periodo periodo = Periodo.validar(inicio != null ? inicio : hoje, fim != null ? fim : hoje,
                MAXIMO_DIAS_HISTORICO);
        exigirAlunoNoEscopo(alunoId);
        if (!fontes.presencaDisponivel()) {
            return doAlunoPeloCore(alunoId, periodo);
        }
        return jornadas.doAlunoNoPeriodo(alunoId, periodo).stream()
                .filter(j -> calendario.ehLetivo(j.data()) || !j.passos().isEmpty())
                .toList();
    }

    /**
     * A jornada de hoje para a ficha (quem chama já validou o escopo). Com a presença no CORE, vazia até ele fechar o
     * dia do aluno: sem leituras, o motor diria que todos estão ausentes.
     */
    public Optional<JornadaDoDia> deHoje(long alunoId) {
        LocalDate hoje = jornadas.hoje();
        return fontes.presencaDisponivel() ? Optional.of(jornadas.doAluno(alunoId, hoje))
                : doAlunoPeloCore(alunoId, new Periodo(hoje, hoje)).stream().findFirst();
    }

    /**
     * DIRETOR e MONITOR só veem alunos que passaram por leitor da sua escola ou do seu veículo.
     * Aluno sem nenhuma leitura não tem vínculo conhecido e fica fora do escopo restrito.
     */
    public void exigirAlunoNoEscopo(long alunoId) {
        Escopo atual = escopo.atual();
        if (atual.perfil().escopoGlobal()) {
            return;
        }
        if (!fontes.presencaDisponivel()) {
            // Sem leituras da PoC, o vínculo do aluno é a escola da matrícula no cadastro.
            Optional<AlunoResumo> aluno = doCadastro(alunoId, jornadas.hoje().getYear());
            if (aluno.isEmpty() || atual.filtrar(List.of(aluno.get()), AlunoResumo::escolaId, AlunoResumo::veiculoId)
                    .isEmpty()) {
                throw new AcessoNegadoException("Aluno fora do seu escopo.");
            }
            return;
        }
        Vinculo vinculo = leiturasDaApi.carregar().vinculosRecentes().getOrDefault(alunoId, Vinculo.NENHUM);
        if (atual.filtrar(List.of(vinculo), Vinculo::escolaId, Vinculo::veiculoId).isEmpty()) {
            throw new AcessoNegadoException("Aluno fora do seu escopo.");
        }
    }

    /**
     * Dias do aluno a partir das linhas diárias do CORE ({@code GET /frequencia} da turma do aluno, filtrado pelo id):
     * presente, atraso e saída antecipada viram {@code NA_ESCOLA} (a regra da taxa do CORE); ausente vira {@code AUSENTE}.
     * Dia que o CORE ainda não fechou não vem na lista e fica sem registro, em vez de virar falta. Sem leituras, não há
     * horários nem tempo de trajeto.
     */
    private List<JornadaDoDia> doAlunoPeloCore(long alunoId, Periodo periodo) {
        LocalDate hoje = jornadas.hoje();
        if (periodo.inicio().isAfter(hoje)) {
            return List.of();
        }
        Optional<AlunoResumo> aluno = doCadastro(alunoId, periodo.fim().getYear());
        Long escolaId = aluno.map(AlunoResumo::escolaId).orElse(null);
        Long turmaId = aluno.map(AlunoResumo::turmaId).orElse(null);
        if (escolaId == null && turmaId == null) {
            return List.of();
        }
        LocalDate fim = periodo.fim().isAfter(hoje) ? hoje : periodo.fim();
        Map<LocalDate, JornadaDoDia> porDia = new TreeMap<>();
        for (PresencaCoreDto p : indicadores.doPeriodo(periodo.inicio(), fim, escolaId, turmaId).valor().itens()) {
            if (p == null || p.aluno() == null || p.aluno().id() == null || p.aluno().id() != alunoId
                    || p.dia() == null || p.dia().length() < 10) {
                continue;
            }
            Optional<SituacaoPresencaCore> situacao = dominios.ler(SituacaoPresencaCore.class, p.situacao());
            if (situacao.isEmpty()) {
                continue;
            }
            LocalDate dia = LocalDate.parse(p.dia().substring(0, 10));
            EstadoJornada estado = situacao.get().contaComoPresenca() ? EstadoJornada.NA_ESCOLA : EstadoJornada.AUSENTE;
            porDia.put(dia, new JornadaDoDia(alunoId, dia, estado, null, null, null, p.escolaId(), null, List.of(),
                    List.of(), LeiturasIgnoradas.NENHUMA, true,
                    new PresencaFechada(Conversoes.paraLong(p.id()), situacao.get().valorNoCore(),
                            Conversoes.paraLong(p.minutosAtraso()), p.primeiraLeitura(),
                            p.ajustadoEm() != null)));
        }
        return List.copyOf(porDia.values());
    }

    private Optional<AlunoResumo> doCadastro(long alunoId, int anoLetivo) {
        return catalogo.doAno(jornadas.carregarBase(), anoLetivo).stream().filter(a -> a.id() == alunoId).findFirst();
    }

    /**
     * @param porEstado contagem de cada estado nas jornadas filtradas (todas as colunas aparecem, mesmo zeradas)
     */
    public record QuadroDoDia(LocalDate data, LocalDateTime avaliadoEm, Map<EstadoJornada, Long> porEstado,
                              Pagina<Linha> jornadas, ResumoJornadas.Descartes descartes,
                              boolean desatualizado, boolean incompleto) {

        public QuadroDoDia {
            // EnumMap mantém a ordem das colunas do quadro (AGUARDANDO → DIVERGENTE).
            porEstado = Collections.unmodifiableMap(new EnumMap<>(porEstado));
        }
    }
}
