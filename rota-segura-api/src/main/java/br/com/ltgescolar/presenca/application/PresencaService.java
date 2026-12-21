package br.com.ltgescolar.presenca.application;

import br.com.ltgescolar.alunos.application.AlunoResumo;
import br.com.ltgescolar.alunos.application.CatalogoAlunosService;
import br.com.ltgescolar.alunos.application.FiltroAlunos;
import br.com.ltgescolar.auth.application.EscopoService;
import br.com.ltgescolar.auth.domain.Escopo;
import br.com.ltgescolar.jornada.application.JornadaService.Base;
import br.com.ltgescolar.jornada.application.JornadaService;
import br.com.ltgescolar.jornada.application.VisaoDoDiaService.Linha;
import br.com.ltgescolar.jornada.application.VisaoDoDiaService.VisaoDoDia;
import br.com.ltgescolar.jornada.application.VisaoDoDiaService;
import br.com.ltgescolar.jornada.domain.EstadoJornada;
import br.com.ltgescolar.jornada.domain.JornadaDoDia.LeiturasIgnoradas;
import br.com.ltgescolar.jornada.domain.JornadaDoDia;
import br.com.ltgescolar.presenca.integration.FonteDePresenca;
import br.com.ltgescolar.presenca.integration.IndicadoresDoCore.Agrupar;
import br.com.ltgescolar.presenca.integration.IndicadoresDoCore;
import br.com.ltgescolar.shared.application.Pagina;
import br.com.ltgescolar.shared.application.Periodo;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import br.com.ltgescolar.shared.integration.core.recurso.FrequenciaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.IndicadoresDiaCoreDto.EscolaDia;
import br.com.ltgescolar.shared.integration.core.recurso.IndicadoresDiaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.PresencaCoreDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

/**
 * Presença do dia e do período. Presente = passou no leitor da escola ({@code NA_ESCOLA}).
 * Frequência = presentes / esperados (alunos com matrícula no ano letivo, dentro dos filtros e do escopo).
 * Sem as leituras ({@link FonteDePresenca#disponivel()}), os números são os do CORE ({@link IndicadoresDoCore}), sem recalcular a regra.
 */
@Service
public class PresencaService {

    /** Período máximo da tendência de frequência. */
    public static final int MAXIMO_DIAS_PERIODO = 92;

    private final JornadaService jornadas;
    private final VisaoDoDiaService visao;
    private final CalendarioLetivo calendario;
    private final EscopoService escopo;
    private final CatalogoAlunosService catalogo;
    private final FonteDePresenca fontePresenca;
    private final IndicadoresDoCore indicadores;

    public PresencaService(JornadaService jornadas, VisaoDoDiaService visao, CalendarioLetivo calendario,
                           EscopoService escopo, CatalogoAlunosService catalogo, FonteDePresenca fontePresenca,
                           IndicadoresDoCore indicadores) {
        this.jornadas = jornadas;
        this.visao = visao;
        this.calendario = calendario;
        this.escopo = escopo;
        this.catalogo = catalogo;
        this.fontePresenca = fontePresenca;
        this.indicadores = indicadores;
    }

    /** Presença de hoje com a lista de quem ainda não chegou (aguardando ou ausente), paginada. */
    public PresencaHoje hoje(FiltroAlunos filtro, Integer pagina, Integer tamanho) {
        Escopo atual = exigirFiltros(filtro);
        LocalDate hoje = jornadas.hoje();
        if (!fontePresenca.disponivel()) {
            return hojeDoCore(hoje, filtro, atual, pagina, tamanho);
        }
        VisaoDoDia doDia = visao.montar(hoje, filtro, atual, jornadas.carregarBase());
        List<Linha> esperados = doDia.linhas().stream().filter(Linha::esperado).toList();

        List<Linha> semPresenca = esperados.stream()
                .filter(l -> l.jornada().estado() == EstadoJornada.AGUARDANDO
                        || l.jornada().estado() == EstadoJornada.AUSENTE)
                .toList();
        return new PresencaHoje(hoje, doDia.resumo().avaliadoEm(), calendario.ehLetivo(hoje),
                contar(esperados), Pagina.de(semPresenca, pagina, tamanho), false, false,
                doDia.resumo().desatualizado(), doDia.resumo().incompleto());
    }

    /** Frequência por dia letivo no período (dias futuros ficam de fora). */
    public PresencaPeriodo periodo(LocalDate inicio, LocalDate fim, FiltroAlunos filtro) {
        Escopo atual = exigirFiltros(filtro);
        LocalDate hoje = jornadas.hoje();
        Periodo periodo = Periodo.validar(inicio != null ? inicio : hoje.minusDays(6), fim != null ? fim : hoje,
                MAXIMO_DIAS_PERIODO);
        if (!fontePresenca.disponivel()) {
            return periodoDoCore(periodo, hoje, filtro, atual);
        }
        Base base = jornadas.carregarBase();

        List<FrequenciaDoDia> dias = periodo.dias().stream()
                .filter(calendario::ehLetivo)
                .filter(d -> !d.isAfter(hoje))
                .map(d -> {
                    List<Linha> esperados = visao.montar(d, filtro, atual, base).linhas().stream()
                            .filter(Linha::esperado).toList();
                    Contagem c = contar(esperados);
                    return new FrequenciaDoDia(d, c.esperados(), c.naEscola(), c.frequencia());
                })
                .toList();
        long esperados = dias.stream().mapToLong(FrequenciaDoDia::esperados).sum();
        long presentes = dias.stream().mapToLong(FrequenciaDoDia::presentes).sum();
        return new PresencaPeriodo(periodo.inicio(), periodo.fim(), dias, percentual(presentes, esperados),
                false, base.desatualizado(), base.incompleto());
    }

    /**
     * Hoje pelos indicadores do CORE. Os nomes de quem não veio só existem depois que o CORE fecha a frequência da
     * escola; antes disso vai só a contagem ({@code listaParcial}). Divergências dependem das leituras: ficam nulas.
     */
    private PresencaHoje hojeDoCore(LocalDate hoje, FiltroAlunos filtro, Escopo atual, Integer pagina, Integer tamanho) {
        ResultadoCache<IndicadoresDiaCoreDto> dia = indicadores.dia(hoje, filtro.escolaId());
        long esperados = 0;
        long naEscola = 0;
        long emTransito = 0;
        long aguardando = 0;
        Long ausentes = null;
        for (EscolaDia e : dia.valor().escolas() == null ? List.<EscolaDia>of() : dia.valor().escolas()) {
            if (e == null || e.escola() == null || !atual.podeVerEscola(e.escola().id())) {
                continue;
            }
            long matriculados = inteiro(e.matriculados());
            long chegaram = inteiro(e.chegaramNaEscola());
            esperados += matriculados;
            naEscola += chegaram;
            emTransito += inteiro(e.emTransito());
            if (e.consolidado() == null) {
                aguardando += Math.max(0, matriculados - chegaram);
            } else {
                ausentes = (ausentes == null ? 0 : ausentes) + inteiro(e.consolidado().ausentes());
            }
        }

        List<Linha> lista = List.of();
        boolean desatualizado = dia.desatualizado();
        boolean incompleto = false;
        if (ausentes != null && ausentes > 0) {
            ResultadoCache<ColecaoPaginada<PresencaCoreDto>> r = indicadores.ausentes(hoje, filtro.escolaId(), filtro.turmaId());
            lista = ausentes(r.valor().itens(), hoje, filtro, atual);
            desatualizado |= r.desatualizado();
            incompleto = r.valor().truncada();
        }
        Contagem contagem = new Contagem(esperados, naEscola, emTransito, aguardando, ausentes, null,
                percentual(naEscola, esperados));
        return new PresencaHoje(hoje, jornadas.agora(), calendario.ehLetivo(hoje), contagem,
                Pagina.de(lista, pagina, tamanho), aguardando > 0,
                filtro.turmaId() != null || filtraAlemDaTurma(filtro), desatualizado, incompleto);
    }

    private List<Linha> ausentes(List<PresencaCoreDto> linhas, LocalDate hoje, FiltroAlunos filtro, Escopo atual) {
        Map<Long, AlunoResumo> alunos = new HashMap<>();
        catalogo.doAno(jornadas.carregarBase(), filtro.anoLetivoOu(hoje.getYear())).forEach(a -> alunos.put(a.id(), a));
        return linhas.stream()
                .filter(p -> p != null && p.aluno() != null && atual.podeVerEscola(p.escolaId()))
                .map(p -> alunos.get(p.aluno().id()))
                .filter(a -> a != null && filtro.aceita(a))
                .map(a -> new Linha(a, new JornadaDoDia(a.id(), hoje, EstadoJornada.AUSENTE, null, null, null,
                        a.escolaId(), null, List.of(), List.of(), LeiturasIgnoradas.NENHUMA), true))
                .toList();
    }

    /** Frequência por dia do CORE; quem é restrito a escolas soma só as suas, mesmo que o CORE devolva mais. */
    private PresencaPeriodo periodoDoCore(Periodo periodo, LocalDate hoje, FiltroAlunos filtro, Escopo atual) {
        LocalDate fim = periodo.fim().isAfter(hoje) ? hoje : periodo.fim();
        Set<Long> escolas = filtro.escolaId() != null || atual.perfil().escopoGlobal()
                ? Collections.singleton(filtro.escolaId()) : atual.escolas();
        Map<LocalDate, long[]> somas = new TreeMap<>();
        boolean desatualizado = false;
        for (Long escolaId : periodo.inicio().isAfter(hoje) ? Set.<Long>of() : escolas) {
            ResultadoCache<List<FrequenciaCoreDto>> r =
                    indicadores.frequencia(periodo.inicio(), fim, Agrupar.DIA, escolaId, filtro.turmaId());
            desatualizado |= r.desatualizado();
            for (FrequenciaCoreDto f : r.valor()) {
                long[] soma = somas.computeIfAbsent(LocalDate.parse(f.chave().substring(0, 10)), d -> new long[2]);
                soma[0] += inteiro(f.total());
                soma[1] += f.contamComoPresentes();
            }
        }
        List<FrequenciaDoDia> dias = new ArrayList<>();
        long esperados = 0;
        long presentes = 0;
        for (Map.Entry<LocalDate, long[]> e : somas.entrySet()) {
            long[] soma = e.getValue();
            dias.add(new FrequenciaDoDia(e.getKey(), soma[0], soma[1], percentual(soma[1], soma[0])));
            esperados += soma[0];
            presentes += soma[1];
        }
        return new PresencaPeriodo(periodo.inicio(), periodo.fim(), dias, percentual(presentes, esperados),
                filtraAlemDaTurma(filtro), desatualizado, false);
    }

    /** O CORE filtra a frequência por escola e turma, não por ano escolar nem turno. */
    private static boolean filtraAlemDaTurma(FiltroAlunos filtro) {
        return filtro.anoEscolar() != null || filtro.turno() != null;
    }

    private static long inteiro(Integer valor) {
        return valor == null ? 0 : valor;
    }

    private Escopo exigirFiltros(FiltroAlunos filtro) {
        if (filtro.escolaId() != null) {
            escopo.exigirEscola(filtro.escolaId());
        }
        return escopo.atual();
    }

    static Contagem contar(List<Linha> esperados) {
        long naEscola = 0;
        long embarcados = 0;
        long aguardando = 0;
        long ausentes = 0;
        long divergentes = 0;
        for (Linha linha : esperados) {
            switch (linha.jornada().estado()) {
                case NA_ESCOLA -> naEscola++;
                case EMBARCADO -> embarcados++;
                case AGUARDANDO -> aguardando++;
                case AUSENTE -> ausentes++;
                case DIVERGENTE -> divergentes++;
            }
        }
        return new Contagem(esperados.size(), naEscola, embarcados, aguardando, ausentes, divergentes,
                percentual(naEscola, esperados.size()));
    }

    /** Percentual com uma casa; nulo quando não há esperados (o card mostra "vazio", não 0%). */
    static BigDecimal percentual(long parte, long total) {
        if (total == 0) {
            return null;
        }
        return BigDecimal.valueOf(parte * 100L).divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    /**
     * @param aguardando  ainda sem chegada; com a presença do CORE inclui quem está no ônibus
     * @param ausentes    nulo enquanto o CORE não fecha o dia de nenhuma escola
     * @param divergentes nulo quando a fonte não traz as leituras
     */
    public record Contagem(long esperados, long naEscola, long embarcados, long aguardando, Long ausentes,
                           Long divergentes, BigDecimal frequencia) {
    }

    /**
     * @param diaLetivo   falso em fim de semana ou dia sem aula configurado
     * @param semPresenca esperados que ainda não passaram no leitor da escola
     * @param listaParcial há alunos sem chegada fora de {@code semPresenca}: a escola ainda não fechou o dia
     * @param filtroParcial algum filtro não vale para a contagem (o CORE só filtra o dia por escola)
     */
    public record PresencaHoje(LocalDate data, LocalDateTime avaliadoEm, boolean diaLetivo, Contagem contagem,
                               Pagina<Linha> semPresenca, boolean listaParcial, boolean filtroParcial,
                               boolean desatualizado, boolean incompleto) {
    }

    public record FrequenciaDoDia(LocalDate data, long esperados, long presentes, BigDecimal frequencia) {
    }

    /**
     * @param frequenciaMedia presentes somados / esperados somados no período
     * @param filtroParcial   ano escolar ou turno filtrados, que o CORE não aplica à frequência
     */
    public record PresencaPeriodo(LocalDate inicio, LocalDate fim, List<FrequenciaDoDia> dias,
                                  BigDecimal frequenciaMedia, boolean filtroParcial, boolean desatualizado, boolean incompleto) {

        public PresencaPeriodo {
            dias = List.copyOf(dias);
        }
    }
}
