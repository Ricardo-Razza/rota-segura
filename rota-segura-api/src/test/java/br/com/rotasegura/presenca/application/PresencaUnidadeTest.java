package br.com.rotasegura.presenca.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PresencaUnidadeTest {

    @Test
    void percentualComUmaCasaENuloSemBase() {
        assertThat(PresencaService.percentual(2, 3)).isEqualByComparingTo(new BigDecimal("66.7"));
        assertThat(PresencaService.percentual(5, 5)).isEqualByComparingTo(new BigDecimal("100"));
        assertThat(PresencaService.percentual(0, 0)).isNull();
    }
}
