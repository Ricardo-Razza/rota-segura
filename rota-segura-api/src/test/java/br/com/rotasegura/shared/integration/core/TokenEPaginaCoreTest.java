package br.com.rotasegura.shared.integration.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class TokenEPaginaCoreTest {

    private static TokenDeServicoCore servico(String token) {
        return new TokenDeServicoCore(new ClienteCoreProperties("http://core.invalid/api/v1", token,
                Duration.ofSeconds(1), Duration.ofSeconds(1), 10, 100));
    }

    @Test
    void tokenDeServicoAceitaComOuSemPrefixoBearer() {
        assertThat(servico("token-ficticio").tokenAtual().valor()).isEqualTo("token-ficticio");
        assertThat(servico("Bearer token-ficticio ").tokenAtual().valor()).isEqualTo("token-ficticio");
        assertThat(servico("bearer token-ficticio").tokenAtual().identidade()).isEqualTo(TokenDeServicoCore.IDENTIDADE);
        assertThat(servico("token-ficticio").tokenAtual().servico()).isTrue();
        assertThat(new TokenCore("token-ficticio", "usuario-a").servico()).isFalse();
    }

    @Test
    void tokenNaoApareceNoToString() {
        assertThat(new TokenCore("segredo-ficticio", "usuario-a").toString())
                .doesNotContain("segredo-ficticio")
                .contains("usuario-a");
    }

    @Test
    void ultimaPaginaSaiDoTotalEDoPerPage() {
        assertThat(new PaginaCore.Meta(1, 2, 5).ultimaPagina()).isEqualTo(3);
        assertThat(new PaginaCore.Meta(1, 2, 4).ultimaPagina()).isEqualTo(2);
        assertThat(new PaginaCore.Meta(1, 100, 0).ultimaPagina()).isEqualTo(1);
        assertThat(new PaginaCore.Meta(1, 0, 10).ultimaPagina()).isEqualTo(1);
    }

    @Test
    void paginaVaziaOuSemMetaNaoTemProxima() {
        assertThat(new PaginaCore<>(List.of(), new PaginaCore.Meta(1, 2, 10)).temProxima()).isFalse();
        assertThat(new PaginaCore<>(List.of("x"), null).temProxima()).isFalse();
        assertThat(new PaginaCore<>(null, null).data()).isEmpty();
        assertThat(new PaginaCore<>(List.of("x"), new PaginaCore.Meta(3, 2, 5)).temProxima()).isFalse();
    }
}
