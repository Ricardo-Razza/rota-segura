package br.com.rotasegura.shared.integration.fonte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import br.com.rotasegura.alunos.integration.AlunosDaPoc;
import br.com.rotasegura.alunos.integration.AlunosDoCore;
import br.com.rotasegura.alunos.integration.FonteDeAlunos;
import br.com.rotasegura.dispositivos.integration.DispositivosDaPoc;
import br.com.rotasegura.dispositivos.integration.DispositivosDoCore;
import br.com.rotasegura.dispositivos.integration.FonteDeDispositivos;
import br.com.rotasegura.presenca.integration.FonteDePresenca;
import br.com.rotasegura.presenca.integration.PresencaAguardandoCore;
import br.com.rotasegura.presenca.integration.PresencaDaPoc;
import br.com.rotasegura.shared.integration.ClienteApiExterna;
import br.com.rotasegura.shared.integration.core.ClienteCore;
import br.com.rotasegura.shared.integration.core.dominio.DominiosDoCore;
import br.com.rotasegura.veiculos.integration.FonteDeVeiculos;
import br.com.rotasegura.veiculos.integration.VeiculosDaPoc;
import br.com.rotasegura.veiculos.integration.VeiculosDoCore;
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
        contexto.withPropertyValues("rota-segura.fonte.alunos=core", "rota-segura.fonte.veiculos=core",
                        "rota-segura.fonte.dispositivos=core", "rota-segura.fonte.permitir-mistura=true")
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
        contexto.withPropertyValues("rota-segura.fonte.veiculos=core").run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ctx.getStartupFailure()).rootCause()
                    .hasMessageContaining("Fontes de dados misturadas")
                    .hasMessageContaining("veiculos=core")
                    .hasMessageContaining("permitir-mistura");
        });
    }

    @Test
    void tudoNoCoreSobeComAPresencaAindaIndisponivel() {
        contexto.withPropertyValues("rota-segura.fonte.alunos=core", "rota-segura.fonte.presenca=core",
                        "rota-segura.fonte.veiculos=core", "rota-segura.fonte.dispositivos=core")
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
        contexto.withPropertyValues("rota-segura.fonte.alunos=cor").run(ctx -> assertThat(ctx).hasFailed());
    }
}
