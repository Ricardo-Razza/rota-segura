package br.com.rotasegura.shared.integration.core;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/** Envelope de lista do CORE: {@code {"data":[...],"meta":{"page","per_page","total"}}}. */
public record PaginaCore<T>(List<T> data, Meta meta) {

    public PaginaCore {
        data = data == null ? List.of() : List.copyOf(data);
    }

    /** Há mais páginas depois desta? Sem {@code meta}, considera que não. */
    public boolean temProxima() {
        return meta != null && meta.temProxima(data.size());
    }

    /** Metadados de paginação do CORE. Não há {@code last_page}: ela sai de {@code total} e {@code per_page}. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Meta(int page, int perPage, int total) {

        public int ultimaPagina() {
            return perPage <= 0 ? page : Math.max(1, (total + perPage - 1) / perPage);
        }

        boolean temProxima(int itensNestaPagina) {
            return itensNestaPagina > 0 && page < ultimaPagina();
        }
    }
}
