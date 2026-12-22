package br.com.ltgescolar.shared.integration.core.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DominiosDoCoreTest {

    /** Cada enum e onde o OpenAPI do CORE declara os valores dele (a partir de components/schemas). */
    private static final Map<Class<? extends ValorDoCore>, String> NO_OPENAPI = Map.of(
            TipoDiaCalendarioCore.class, "/DiaCalendarioResource/properties/tipo/enum",
            TurnoCore.class, "/TurmaResource/properties/turno/properties/nome/enum",
            SituacaoAlunoCore.class, "/AlunoResource/properties/situacao/enum",
            SituacaoTurmaCore.class, "/TurmaResource/properties/situacao/enum",
            EscopoPerfilCore.class, "/PerfilResource/properties/escopo/enum",
            TipoLeitorCore.class, "/SalvarLeitorRequest/properties/tipo/enum");

    private final AtomicReference<Instant> agora = new AtomicReference<>(Instant.parse("2026-12-05T12:00:00Z"));
    private PendenciasDeDominioCore pendencias;
    private DominiosDoCore dominios;

    @BeforeEach
    void montar() {
        Clock relogio = new Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return agora.get();
            }
        };
        pendencias = new PendenciasDeDominioCore(relogio);
        dominios = new DominiosDoCore(pendencias);
    }

    @Test
    void valorConhecidoViraAConstante() {
        assertThat(dominios.ler(TipoDiaCalendarioCore.class, "sabado_letivo")).contains(TipoDiaCalendarioCore.SABADO_LETIVO);
        assertThat(dominios.ler(TurnoCore.class, " vespertino ")).contains(TurnoCore.VESPERTINO);
        assertThat(dominios.ler(TipoLeitorCore.class, "veicular")).contains(TipoLeitorCore.VEICULAR);
        assertThat(pendencias.vistasNosUltimos(Duration.ofDays(1))).isEmpty();
    }

    @Test
    void valorDesconhecidoNaoEhAdivinhadoEViraPendencia() {
        assertThat(dominios.ler(TipoDiaCalendarioCore.class, "ponto_facultativo")).isEmpty();
        // Maiúsculo não é o formato do contrato: também é desconhecido, sem palpite.
        assertThat(dominios.ler(TipoDiaCalendarioCore.class, "SABADO_LETIVO")).isEmpty();
        assertThat(dominios.ler(TipoDiaCalendarioCore.class, "ponto_facultativo")).isEmpty();

        assertThat(pendencias.vistasNosUltimos(Duration.ofDays(1)))
                .extracting(PendenciasDeDominioCore.Pendencia::dominio, PendenciasDeDominioCore.Pendencia::valor,
                        PendenciasDeDominioCore.Pendencia::ocorrencias)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("calendario.tipo", "ponto_facultativo", 2L),
                        org.assertj.core.groups.Tuple.tuple("calendario.tipo", "SABADO_LETIVO", 1L));
    }

    @Test
    void campoAusenteNaoEhPendencia() {
        assertThat(dominios.ler(SituacaoAlunoCore.class, null)).isEmpty();
        assertThat(dominios.ler(SituacaoAlunoCore.class, "  ")).isEmpty();
        assertThat(pendencias.vistasNosUltimos(Duration.ofDays(1))).isEmpty();
    }

    @Test
    void pendenciaAntigaSaiDaJanela() {
        dominios.ler(TurnoCore.class, "madrugada");
        agora.set(agora.get().plus(Duration.ofHours(25)));

        assertThat(pendencias.vistasNosUltimos(Duration.ofHours(24))).isEmpty();
    }

    @Test
    void valorEstranhoEhMascaradoECortado() {
        assertThat(PendenciasDeDominioCore.higienizar("sabado letivo")).isEqualTo("sabado?letivo");
        assertThat(PendenciasDeDominioCore.higienizar("Fulano de Tal da Silva Sauro")).isEqualTo("Fulano?de?Tal?da?Sil…");
        assertThat(PendenciasDeDominioCore.higienizar("a@b.com")).isEqualTo("a?b.com");
    }

    @Test
    void naoGuardaPendenciasSemFim() {
        for (int i = 0; i < PendenciasDeDominioCore.MAXIMO + 50; i++) {
            dominios.ler(TurnoCore.class, "turno_" + i);
        }
        assertThat(pendencias.vistasNosUltimos(Duration.ofDays(1))).hasSize(PendenciasDeDominioCore.MAXIMO);
    }

    @Test
    void valorEnviadoAoCoreEhOMinusculoDoContrato() {
        assertThat(DominiosDoCore.paraCore(TipoDiaCalendarioCore.SABADO_LETIVO)).isEqualTo("sabado_letivo");
    }

    @Test
    void todosOsEnumsSeguemOContratoECabemNoAlerta() {
        for (Class<? extends ValorDoCore> tipo : NO_OPENAPI.keySet()) {
            ValorDoCore[] constantes = tipo.getEnumConstants();
            String dominio = constantes[0].dominio();
            assertThat(dominio).as(tipo.getSimpleName()).hasSizeLessThanOrEqualTo(18);
            for (ValorDoCore c : constantes) {
                assertThat(c.dominio()).as(tipo.getSimpleName()).isEqualTo(dominio);
                assertThat(c.valorNoCore()).as(tipo.getSimpleName()).matches("[a-z0-9_]+");
                assertThat(((Enum<?>) c).name()).isEqualTo(c.valorNoCore().toUpperCase());
            }
        }
    }

    /** Se o CORE mudar um conjunto de valores e o OpenAPI for atualizado, este teste aponta o enum a ajustar. */
    @Test
    void marcaDaFrequenciaDoAlunoBateComAsDuasVariantesDoOpenApi() throws IOException {
        JsonNode variantes = new ObjectMapper().readTree(Path.of("..", "docs", "core-openapi.json").toFile())
                .at("/paths/~1v1~1alunos~1{aluno}~1frequencia/get/responses/200/content/application~1json/schema"
                        + "/properties/data/items/anyOf");
        List<String> noOpenApi = new ArrayList<>();
        variantes.forEach(v -> v.at("/properties/marca/enum").forEach(m -> {
            if (!m.isNull()) {
                noOpenApi.add(m.asText());
            }
        }));
        List<String> noPainel = Arrays.stream(MarcaFrequenciaCore.values()).map(ValorDoCore::valorNoCore).toList();
        assertThat(noPainel).containsExactlyInAnyOrderElementsOf(noOpenApi);
    }

    @Test
    void enumsBatemComOOpenApiDoCore() throws IOException {
        JsonNode schemas = new ObjectMapper().readTree(Path.of("..", "docs", "core-openapi.json").toFile())
                .path("components").path("schemas");
        for (var entrada : NO_OPENAPI.entrySet()) {
            JsonNode lista = schemas.at(entrada.getValue());
            assertThat(lista.isArray()).as("enum de %s no OpenAPI (%s)", entrada.getKey().getSimpleName(),
                    entrada.getValue()).isTrue();
            List<String> noOpenApi = new ArrayList<>();
            lista.forEach(v -> noOpenApi.add(v.asText()));
            List<String> noPainel = Arrays.stream(entrada.getKey().getEnumConstants())
                    .map(ValorDoCore::valorNoCore).toList();
            assertThat(noPainel).as(entrada.getKey().getSimpleName()).containsExactlyInAnyOrderElementsOf(noOpenApi);
        }
    }
}
