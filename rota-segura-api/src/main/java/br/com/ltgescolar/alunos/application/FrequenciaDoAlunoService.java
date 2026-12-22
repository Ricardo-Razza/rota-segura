package br.com.ltgescolar.alunos.application;

import br.com.ltgescolar.jornada.application.JornadasPainelService;
import br.com.ltgescolar.presenca.integration.IndicadoresDoCore;
import br.com.ltgescolar.shared.application.Periodo;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import br.com.ltgescolar.shared.integration.core.dominio.DominiosDoCore;
import br.com.ltgescolar.shared.integration.core.dominio.MarcaFrequenciaCore;
import br.com.ltgescolar.shared.integration.core.recurso.FrequenciaDoAlunoCoreDto;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Frequência de um aluno como o CORE consolida ({@code GET /v1/alunos/{aluno}/frequencia}, o mesmo cálculo do app dos
 * pais). O painel só converte a marca: não recalcula presença.
 */
@Service
public class FrequenciaDoAlunoService {

    /** O CORE aceita até um ano por consulta. */
    public static final int MAXIMO_DIAS = 366;

    private final IndicadoresDoCore indicadores;
    private final DominiosDoCore dominios;
    private final JornadasPainelService painel;

    public FrequenciaDoAlunoService(IndicadoresDoCore indicadores, DominiosDoCore dominios,
                                    JornadasPainelService painel) {
        this.indicadores = indicadores;
        this.dominios = dominios;
        this.painel = painel;
    }

    public FrequenciaDoAluno doAluno(long alunoId, LocalDate inicio, LocalDate fim) {
        Periodo periodo = Periodo.validar(inicio, fim, MAXIMO_DIAS);
        painel.exigirAlunoNoEscopo(alunoId);
        ResultadoCache<List<FrequenciaDoAlunoCoreDto>> resposta =
                indicadores.doAluno(alunoId, periodo.inicio(), periodo.fim());
        List<DiaDeFrequencia> dias = new ArrayList<>();
        for (FrequenciaDoAlunoCoreDto item : resposta.valor() == null ? List.<FrequenciaDoAlunoCoreDto>of()
                : resposta.valor()) {
            if (item == null || item.data() == null || item.data().length() < 10) {
                continue;
            }
            marca(item.marca()).ifPresent(marca -> dias.add(new DiaDeFrequencia(
                    LocalDate.parse(item.data().substring(0, 10)), marca, item.entradaEm(), item.atrasoMin())));
        }
        return new FrequenciaDoAluno(dias, resposta.desatualizado());
    }

    /** Marca nula é dia com aula ainda sem consolidação; marca desconhecida fica de fora (e vira pendência). */
    private Optional<Marca> marca(String valor) {
        if (valor == null) {
            return Optional.of(Marca.PENDENTE);
        }
        return dominios.ler(MarcaFrequenciaCore.class, valor).map(m -> switch (m) {
            case PRESENCA -> Marca.PRESENCA;
            case ATRASO -> Marca.ATRASO;
            case FALTA -> Marca.FALTA;
            case SEM_AULA -> Marca.SEM_AULA;
        });
    }

    /** Como o dia ficou. {@code PENDENTE}: tem aula, mas o CORE ainda não fechou. */
    public enum Marca { PRESENCA, ATRASO, FALTA, SEM_AULA, PENDENTE }

    /**
     * @param entradaEm a entrada do aluno, como vem do CORE; nula sem presença
     * @param atrasoMin só em {@code ATRASO}
     */
    public record DiaDeFrequencia(LocalDate data, Marca marca, String entradaEm, Long atrasoMin) {
    }

    /** @param desatualizado o CORE falhou e estes são os últimos dados bons */
    public record FrequenciaDoAluno(List<DiaDeFrequencia> dias, boolean desatualizado) {

        public FrequenciaDoAluno {
            dias = List.copyOf(dias);
        }
    }
}
