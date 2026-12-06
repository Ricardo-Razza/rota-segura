package br.com.rotasegura.presenca.application;

import br.com.rotasegura.presenca.integration.CalendarioEscolar;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Dias letivos da rede, pelo calendário escolar do CORE (feriados, recessos e sábados letivos vêm do cadastro).
 * <p>
 * Reserva: segunda a sexta quando nenhuma escola tem o ano gerado ou quando o CORE não responde, para as telas não
 * quebrarem. Cada consulta lê o calendário de cada ano no máximo uma vez.
 */
@Component
public class CalendarioLetivo {

    private static final Logger log = LoggerFactory.getLogger(CalendarioLetivo.class);

    private final CalendarioEscolar calendario;

    public CalendarioLetivo(CalendarioEscolar calendario) {
        this.calendario = calendario;
    }

    public boolean ehLetivo(LocalDate dia) {
        return new Consulta().ehLetivo(dia);
    }

    /** Os {@code quantidade} dias letivos imediatamente anteriores a {@code dia}, do mais recente ao mais antigo. */
    public List<LocalDate> letivosAntes(LocalDate dia, int quantidade) {
        Consulta consulta = new Consulta();
        List<LocalDate> dias = new ArrayList<>();
        LocalDate cursor = dia.minusDays(1);
        // Teto de busca: evita laço longo se o calendário marcar muitos dias sem aula seguidos.
        for (int i = 0; i < 366 && dias.size() < quantidade; i++, cursor = cursor.minusDays(1)) {
            if (consulta.ehLetivo(cursor)) {
                dias.add(cursor);
            }
        }
        return dias;
    }

    /** Dias letivos de {@code inicio} a {@code fim}, inclusive. */
    public List<LocalDate> letivosEntre(LocalDate inicio, LocalDate fim) {
        Consulta consulta = new Consulta();
        return inicio.datesUntil(fim.plusDays(1)).filter(consulta::ehLetivo).toList();
    }

    private static boolean diaDeSemana(LocalDate dia) {
        DayOfWeek semana = dia.getDayOfWeek();
        return semana != DayOfWeek.SATURDAY && semana != DayOfWeek.SUNDAY;
    }

    /** Calendário lido por ano durante uma consulta. */
    private final class Consulta {

        private final Map<Integer, Optional<Set<LocalDate>>> porAno = new HashMap<>();

        boolean ehLetivo(LocalDate dia) {
            return porAno.computeIfAbsent(dia.getYear(), this::doAno)
                    .map(letivos -> letivos.contains(dia))
                    .orElseGet(() -> diaDeSemana(dia));
        }

        private Optional<Set<LocalDate>> doAno(int ano) {
            try {
                return calendario.diasLetivos(ano);
            } catch (RuntimeException e) {
                log.warn("Calendário escolar indisponível; usando segunda a sexta. ano={} erro={}", ano,
                        e.getClass().getSimpleName());
                return Optional.empty();
            }
        }
    }
}
