package br.com.rotasegura.presenca.integration;

import br.com.rotasegura.shared.integration.core.ClienteCore;
import br.com.rotasegura.shared.integration.core.PaginaCore;
import br.com.rotasegura.shared.integration.core.RecursoCore;
import br.com.rotasegura.shared.integration.core.recurso.DiaCalendarioCoreDto;
import br.com.rotasegura.shared.integration.core.recurso.EscolaCoreDto;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

/**
 * Calendário escolar pela API v1 do CORE: {@code GET /escolas} e, para cada escola, {@code GET
 * /escolas/{id}/calendario} do ano inteiro (listas em cache no {@link ClienteCore}).
 * <p>
 * Um dia é letivo para a rede quando alguma escola cobra presença nele. Escola sem o ano gerado no calendário não
 * entra na conta, para não anular os feriados das outras.
 */
@Component
public class CalendarioEscolarDoCore implements CalendarioEscolar {

    private static final ParameterizedTypeReference<PaginaCore<EscolaCoreDto>> ESCOLAS =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<ClienteCore.Envelope<List<DiaCalendarioCoreDto>>> DIAS =
            new ParameterizedTypeReference<>() {
            };

    private final ClienteCore core;

    public CalendarioEscolarDoCore(ClienteCore core) {
        this.core = core;
    }

    @Override
    public Optional<Set<LocalDate>> diasLetivos(int ano) {
        Set<LocalDate> letivos = new HashSet<>();
        boolean algumaEscolaComCalendario = false;
        for (EscolaCoreDto escola : core.todas(RecursoCore.ESCOLAS, "/escolas", ESCOLAS).valor().itens()) {
            if (escola == null || escola.id() == null) {
                continue;
            }
            String caminho = "/escolas/" + escola.id() + "/calendario?inicio=" + LocalDate.of(ano, 1, 1)
                    + "&fim=" + LocalDate.of(ano, 12, 31);
            List<DiaCalendarioCoreDto> dias = core.um(RecursoCore.CALENDARIO, caminho, DIAS).valor();
            if (dias == null || dias.isEmpty()) {
                continue;
            }
            algumaEscolaComCalendario = true;
            for (DiaCalendarioCoreDto dia : dias) {
                if (dia != null && Boolean.TRUE.equals(dia.cobraPresenca())) {
                    data(dia.dia()).ifPresent(letivos::add);
                }
            }
        }
        return algumaEscolaComCalendario ? Optional.of(Set.copyOf(letivos)) : Optional.empty();
    }

    private static Optional<LocalDate> data(String texto) {
        if (texto == null || texto.length() < 10) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(texto.substring(0, 10)));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
