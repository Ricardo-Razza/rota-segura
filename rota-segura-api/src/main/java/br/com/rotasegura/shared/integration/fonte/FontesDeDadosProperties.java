package br.com.rotasegura.shared.integration.fonte;

import java.util.EnumSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Fonte de dados de cada feature ({@code rota-segura.fonte.<feature>: poc | core}). O adaptador de cada feature é
 * escolhido por {@code @ConditionalOnProperty}; os serviços só conhecem as interfaces {@code FonteDe...}.
 * <p>
 * Presença no CORE ainda não existe (Etapa 5, ROTAS-23): com {@code presenca: core} o painel usa os cadastros do
 * CORE e mostra a presença como "ainda não disponível" ({@link #presencaDisponivel()}).
 * <p>
 * A subida do Spring é barrada com:
 * <ul>
 *   <li>fontes misturadas: presença, leitores, veículos e alunos se cruzam pelos ids (a leitura aponta para o
 *   leitor, que aponta para o veículo e a escola, e o aluno para a matrícula). Os ids da PoC e do CORE são
 *   diferentes, então misturar quebra a jornada e os alertas sem erro visível. Para testar uma tela isolada em
 *   desenvolvimento, {@code permitir-mistura: true} libera, com aviso no log.</li>
 * </ul>
 */
@ConfigurationProperties(prefix = "rota-segura.fonte")
public record FontesDeDadosProperties(
        @DefaultValue("poc") Fonte alunos,
        @DefaultValue("poc") Fonte presenca,
        @DefaultValue("poc") Fonte veiculos,
        @DefaultValue("poc") Fonte dispositivos,
        @DefaultValue("false") boolean permitirMistura) {

    private static final Logger log = LoggerFactory.getLogger(FontesDeDadosProperties.class);

    public FontesDeDadosProperties {
        Set<Fonte> usadas = EnumSet.of(alunos, presenca, veiculos, dispositivos);
        if (usadas.size() > 1) {
            String fontes = "alunos=%s, presenca=%s, veiculos=%s, dispositivos=%s"
                    .formatted(alunos, presenca, veiculos, dispositivos).toLowerCase();
            if (!permitirMistura) {
                throw new IllegalStateException("Fontes de dados misturadas (" + fontes + "). Presença, leitores,"
                        + " veículos e alunos se cruzam pelos ids, e os ids da PoC e do CORE são diferentes: a jornada"
                        + " e os alertas quebrariam sem erro visível. Use a mesma fonte nas quatro ou, só para testar"
                        + " uma tela, rota-segura.fonte.permitir-mistura=true.");
            }
            log.warn("Fontes de dados misturadas ({}): jornada, alertas e rastreamento podem não cruzar os ids."
                    + " Use só para testes.", fontes);
        }
    }

    /** Falso enquanto a presença vem do CORE, que ainda não tem as leituras (ver {@code PresencaAguardandoCore}). */
    public boolean presencaDisponivel() {
        return presenca != Fonte.CORE;
    }
}
