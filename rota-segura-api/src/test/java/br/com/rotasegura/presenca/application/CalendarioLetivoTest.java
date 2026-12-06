package br.com.rotasegura.presenca.application;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.rotasegura.presenca.integration.CalendarioEscolar;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Dias letivos vindos do calendário escolar do CORE, com segunda a sexta como reserva. Datas fictícias. */
class CalendarioLetivoTest {

    private static final LocalDate SEGUNDA = LocalDate.of(2026, 3, 9);
    private static final LocalDate TERCA_FERIADO = LocalDate.of(2026, 3, 10);
    private static final LocalDate SABADO_LETIVO = LocalDate.of(2026, 3, 14);
    private static final LocalDate DOMINGO = LocalDate.of(2026, 3, 15);

    @Test
    void comCalendarioValeOQueOCoreMarcaComoLetivo() {
        CalendarioLetivo calendario = new CalendarioLetivo(ano -> Optional.of(Set.of(SEGUNDA, SABADO_LETIVO)));

        assertThat(calendario.ehLetivo(SEGUNDA)).as("dia letivo").isTrue();
        assertThat(calendario.ehLetivo(TERCA_FERIADO)).as("feriado: dia de semana fora do calendário").isFalse();
        assertThat(calendario.ehLetivo(SABADO_LETIVO)).as("sábado letivo").isTrue();
        assertThat(calendario.ehLetivo(DOMINGO)).isFalse();
    }

    @Test
    void semCalendarioGeradoValeSegundaASexta() {
        CalendarioLetivo calendario = new CalendarioLetivo(ano -> Optional.empty());

        assertThat(calendario.ehLetivo(SEGUNDA)).isTrue();
        assertThat(calendario.ehLetivo(TERCA_FERIADO)).isTrue();
        assertThat(calendario.ehLetivo(SABADO_LETIVO)).isFalse();
        assertThat(calendario.ehLetivo(DOMINGO)).isFalse();
    }

    @Test
    void comOCoreForDoArValeSegundaASextaSemDerrubarATela() {
        CalendarioLetivo calendario = new CalendarioLetivo(ano -> {
            throw new IllegalStateException("CORE fora do ar");
        });

        assertThat(calendario.ehLetivo(SEGUNDA)).isTrue();
        assertThat(calendario.ehLetivo(SABADO_LETIVO)).isFalse();
        assertThat(calendario.letivosEntre(SEGUNDA, DOMINGO)).hasSize(5);
    }

    @Test
    void letivosAntesAtravessaOAnoEConsultaCadaAnoUmaVezPorChamada() {
        List<Integer> consultas = new ArrayList<>();
        LocalDate primeiroDia2026 = LocalDate.of(2026, 2, 2);
        CalendarioEscolar escolar = ano -> {
            consultas.add(ano);
            // 2026 com calendário (só dois dias); 2025 sem calendário gerado.
            return ano == 2026 ? Optional.of(Set.of(primeiroDia2026, LocalDate.of(2026, 2, 3))) : Optional.empty();
        };
        CalendarioLetivo calendario = new CalendarioLetivo(escolar);

        List<LocalDate> dias = calendario.letivosAntes(LocalDate.of(2026, 2, 4), 4);

        assertThat(dias).containsExactly(LocalDate.of(2026, 2, 3), primeiroDia2026,
                LocalDate.of(2025, 12, 31), LocalDate.of(2025, 12, 30));
        assertThat(consultas).containsExactly(2026, 2025);
    }

    @Test
    void letivosEntreUsaOCalendarioDoAno() {
        CalendarioLetivo calendario = new CalendarioLetivo(ano -> Optional.of(Set.of(SEGUNDA, SABADO_LETIVO)));

        assertThat(calendario.letivosEntre(SEGUNDA, DOMINGO)).containsExactly(SEGUNDA, SABADO_LETIVO);
    }
}
