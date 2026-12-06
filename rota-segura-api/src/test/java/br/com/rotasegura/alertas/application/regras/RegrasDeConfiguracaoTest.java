package br.com.rotasegura.alertas.application.regras;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.rotasegura.alertas.application.ContextoAvaliacao;
import br.com.rotasegura.alertas.domain.EntidadeAlerta;
import br.com.rotasegura.alertas.domain.Ocorrencia;
import br.com.rotasegura.alertas.domain.TipoAlerta;
import br.com.rotasegura.jornada.domain.Severidade;
import br.com.rotasegura.shared.integration.core.dominio.PendenciasDeDominioCore;
import br.com.rotasegura.shared.integration.core.dominio.PendenciasDeDominioCore.Pendencia;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegrasDeConfiguracaoTest {

    @Test
    void valorDoCoreDesconhecidoViraAlertaDeConfiguracaoSemEscola() {
        PendenciasDeDominioCore pendencias = mock(PendenciasDeDominioCore.class);
        Instant agora = Instant.parse("2026-12-05T12:00:00Z");
        when(pendencias.vistasNosUltimos(RegrasDeConfiguracao.ValorDoCoreDesconhecido.PERIODO)).thenReturn(List.of(
                new Pendencia("calendario.tipo", "ponto_facultativo", agora, agora, 3)));
        ContextoAvaliacao ctx = mock(ContextoAvaliacao.class);
        when(ctx.janelaDoDia()).thenReturn("2026-12-05");

        List<Ocorrencia> ocorrencias = new RegrasDeConfiguracao.ValorDoCoreDesconhecido(pendencias).avaliar(ctx);

        assertThat(ocorrencias).singleElement().satisfies(o -> {
            assertThat(o.tipo()).isEqualTo(TipoAlerta.VALOR_DE_DOMINIO_DESCONHECIDO);
            assertThat(o.severidade()).isEqualTo(Severidade.ATENCAO);
            assertThat(o.entidade()).isEqualTo(EntidadeAlerta.CONFIGURACAO);
            assertThat(o.entidadeId()).isEqualTo("calendario.tipo:ponto_facultativo").hasSizeLessThanOrEqualTo(40);
            assertThat(o.rotulo()).isEqualTo("calendario.tipo");
            assertThat(o.janela()).isEqualTo("2026-12-05");
            assertThat(o.escolaId()).isNull();
            assertThat(o.veiculoId()).isNull();
            assertThat(o.mensagem()).contains("\"ponto_facultativo\"", "calendario.tipo", "3 vezes", "ignorados");
        });
    }

    @Test
    void semPendenciaNaoHaAlerta() {
        PendenciasDeDominioCore pendencias = mock(PendenciasDeDominioCore.class);
        when(pendencias.vistasNosUltimos(RegrasDeConfiguracao.ValorDoCoreDesconhecido.PERIODO)).thenReturn(List.of());

        assertThat(new RegrasDeConfiguracao.ValorDoCoreDesconhecido(pendencias).avaliar(mock(ContextoAvaliacao.class)))
                .isEmpty();
    }
}
