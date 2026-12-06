package br.com.rotasegura.presenca.integration;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

/** Calendário escolar da rede, lido do CORE ({@link CalendarioEscolarDoCore}). */
public interface CalendarioEscolar {

    /**
     * Dias do {@code ano} em que alguma escola cobra presença.
     *
     * @return vazio se nenhuma escola tiver o ano gerado no calendário
     * @throws RuntimeException se o CORE não responder
     */
    Optional<Set<LocalDate>> diasLetivos(int ano);
}
