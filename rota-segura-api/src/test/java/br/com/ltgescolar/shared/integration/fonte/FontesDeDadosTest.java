package br.com.ltgescolar.shared.integration.fonte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import br.com.ltgescolar.alunos.integration.AlunosDaPoc;
import br.com.ltgescolar.alunos.integration.AlunosDoCore;
import br.com.ltgescolar.alunos.integration.FonteDeAlunos;
import br.com.ltgescolar.dispositivos.integration.DispositivosDaPoc;
import br.com.ltgescolar.dispositivos.integration.DispositivosDoCore;
import br.com.ltgescolar.dispositivos.integration.FonteDeDispositivos;
import br.com.ltgescolar.presenca.integration.FonteDePresenca;
import br.com.ltgescolar.presenca.integration.PresencaAguardandoCore;
import br.com.ltgescolar.presenca.integration.PresencaDaPoc;
import br.com.ltgescolar.shared.integration.ClienteApiExterna;
import br.com.ltgescolar.shared.integration.core.ClienteCore;
import br.com.ltgescolar.shared.integration.core.dominio.DominiosDoCore;
import br.com.ltgescolar.veiculos.integration.FonteDeVeiculos;
import br.com.ltgescolar.veiculos.integration.VeiculosDaPoc;
import br.com.ltgescolar.veiculos.integration.VeiculosDoCore;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** A fonte de cada feature sai do application.yml; a subida é barrada quando a combinação quebraria a jornada. */
class FontesDeDadosTest {

    @Configuration
    @EnableConfigurationProperties(FontesDeDadosProperties.class)
    @Import({AlunosDaPoc.class, AlunosDoCore.class, PresencaDaPoc.class, PresencaAguardandoCore.class, VeiculosDaPoc.class, VeiculosDoCore.class,
            DispositivosDaPoc.class, DispositivosDoCore.class})
    static class Adaptadores {
    }

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withUserConfiguration(Adaptadores.class)
            .withBean(ClienteApiExterna.class, () -> mock(ClienteApiExterna.class))
            .withBean(ClienteCore.class, () -> mock(ClienteCore.class))
            .withBean(DominiosDoCore.class, () -> mock(DominiosDoCore.class));

    @Test
    void semConfiguracaoTudoLeDaPoc() {
        contexto.run(ctx -> {
            assertThat(ctx).hasNotFailed();
            assertThat(ctx.getBean(FonteDeAlunos.class)).isInstanceOf(AlunosDaPoc.class);
            assertThat(ctx.getBean(FonteDePresenca.class)).isInstanceOf(PresencaDaPoc.class);
            assertThat(ctx.getBean(FonteDeVeiculos.class)).isInstanceOf(VeiculosDaPoc.class);
            assertThat(ctx.getBean(FonteDeDispositivos.class)).isInstanceOf(DispositivosDaPoc.class);
        });
    }

    @Test
    void cadaFeatureTrocaDeFonteSoPelaConfiguracao() {
        contexto.withPropertyValues("ltgescolar.fonte.alunos=core", "ltgescolar.fonte.veiculos=core",
                        "ltgescolar.fonte.dispositivos=core", "ltgescolar.fonte.permitir-mistura=true")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    assertThat(ctx.getBean(FonteDeAlunos.class)).isInstanceOf(AlunosDoCore.class);
                    assertThat(ctx.getBean(FonteDeVeiculos.class)).isInstanceOf(VeiculosDoCore.class);
                    assertThat(ctx.getBean(FonteDeDispositivos.class)).isInstanceOf(DispositivosDoCore.class);
                    assertThat(ctx.getBean(FonteDePresenca.class)).isInstanceOf(PresencaDaPoc.class);
                });
    }

    @Test
    void fontesMisturadasBarramASubida() {
        contexto.withPropertyValues("ltgescolar.fonte.veiculos=core").run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ctx.getStartupFailure()).rootCause()
                    .hasMessageContaining("Fontes de dados misturadas")
                    .hasMessageContaining("veiculos=core")
                    .hasMessageContaining("permitir-mistura");
        });
    }

    @Test
    void tudoNoCoreSobeComAPresencaAindaIndisponivel() {
        contexto.withPropertyValues("ltgescolar.fonte.alunos=core", "ltgescolar.fonte.presenca=core",
                        "ltgescolar.fonte.veiculos=core", "ltgescolar.fonte.dispositivos=core")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    assertThat(ctx.getBean(FontesDeDadosProperties.class).presencaDisponivel()).isFalse();
                    FonteDePresenca presenca = ctx.getBean(FonteDePresenca.class);
                    assertThat(presenca).isInstanceOf(PresencaAguardandoCore.class);
                    assertThat(presenca.listarTodas().valor().itens()).isEmpty();
                });
    }

    @Test
    void fonteInvalidaBarraASubida() {
        contexto.withPropertyValues("ltgescolar.fonte.alunos=cor").run(ctx -> assertThat(ctx).hasFailed());
    }
}
