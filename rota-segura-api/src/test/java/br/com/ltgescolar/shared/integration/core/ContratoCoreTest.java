package br.com.ltgescolar.shared.integration.core;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.ltgescolar.alunos.integration.AlunoDto;
import br.com.ltgescolar.alunos.integration.AlunosDoCore;
import br.com.ltgescolar.dispositivos.integration.DispositivoFacialDto;
import br.com.ltgescolar.dispositivos.integration.DispositivosDoCore;
import br.com.ltgescolar.presenca.integration.CalendarioEscolarDoCore;
import br.com.ltgescolar.shared.integration.core.recurso.AlunoCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.DiaCalendarioCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.EscolaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.FrequenciaDoAlunoCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.LeitorCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.PosicaoCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.PresencaCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.SituacaoCoreDto;
import br.com.ltgescolar.shared.integration.core.recurso.VeiculoCoreDto;
import br.com.ltgescolar.veiculos.integration.DadosVeiculoDto;
import br.com.ltgescolar.veiculos.integration.VeiculosDoCore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.io.IOException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/**
 * Contrato do painel com a API v1 do CORE, a partir de {@code docs/core-openapi.json}.
 * <ul>
 *   <li>cada campo que os records do CORE leem precisa existir no OpenAPI, com tipo compatível;</li>
 *   <li>os endpoints usados precisam existir;</li>
 *   <li>stubs do WireMock são gerados do OpenAPI e os adaptadores {@code ...DoCore} precisam lê-los.</li>
 * </ul>
 * No CI, o workflow {@code contrato-core.yml} baixa o OpenAPI atual da homologação antes de rodar este teste: se o
 * CORE mudar um campo que o painel usa, ele falha.
 */
class ContratoCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String SCHEMAS = "#/components/schemas/";
    private static final String POSICAO = "/paths/~1v1~1veiculos~1{veiculo}~1posicao/get/responses/200/content"
            + "/application~1json/schema";

    /** Endpoints que o painel chama (GET). */
    private static final List<String> ENDPOINTS = List.of("/v1/situacao", "/v1/alunos", "/v1/alunos/{aluno}",
            "/v1/veiculos", "/v1/veiculos/{veiculo}/posicao", "/v1/veiculos/{veiculo}/viagens",
            "/v1/leitores", "/v1/escolas",
            "/v1/escolas/{escola}/calendario", "/v1/indicadores/dia", "/v1/indicadores/frequencia", "/v1/frequencia",
            "/v1/alunos/{aluno}/frequencia");

    /**
     * Onde o OpenAPI do CORE está errado ou incompleto, conferido na homologação em 2026-12-05 (chave
     * {@code Schema.campo}). O campo ainda precisa existir no OpenAPI; só a descrição dele é substituída.
     * Ao corrigirem o OpenAPI, a entrada pode sair daqui.
     */
    private static final Map<String, String> CORRECOES = Map.of(
            // OpenAPI: array ou nulo. Real: o objeto da matrícula vigente.
            "AlunoResource.matricula_vigente", "{\"$ref\":\"" + SCHEMAS + "MatriculaResource\"}",
            // OpenAPI: itens sem schema.
            "AlunoResource.matriculas", "{\"type\":\"array\",\"items\":{\"$ref\":\"" + SCHEMAS + "MatriculaResource\"}}",
            // OpenAPI: array de string. Real: envio da biometria a cada leitor.
            "AlunoResource.leitores", "{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":"
                    + "{\"leitor_id\":{\"type\":\"integer\"},\"enviado\":{\"type\":\"boolean\"}}}}",
            // OpenAPI: itens sem schema. Real (hml, 2026-12-05): VinculoResponsavelResource.
            "AlunoResource.responsaveis", "{\"type\":\"array\",\"items\":{\"$ref\":\"" + SCHEMAS + "VinculoResponsavelResource\"}}",
            // OpenAPI: só o id. Real: a turma completa.
            "MatriculaResource.turma", "{\"$ref\":\"" + SCHEMAS + "TurmaResource\"}",
            // OpenAPI: sem tipo. Real: texto ("5º ano").
            "TurmaResource.serie", "{\"type\":\"string\"}",
            // OpenAPI: string livre. Os valores são os do SalvarLeitorRequest.
            "LeitorResource.tipo", "{\"type\":\"string\",\"enum\":[\"veicular\",\"escolar\"]}",
            // OpenAPI: string sem formato. Real (hml, 2026-12-06): data ISO, ex. "2026-02-02".
            "DiaCalendarioResource.dia", "{\"type\":\"string\",\"format\":\"date\"}",
            // OpenAPI: ids como string. Real (hml, 2026-12-15): inteiros.
            "PresencaResource.aluno", "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"integer\"},"
                    + "\"nome\":{\"type\":\"string\"}}}",
            "PresencaResource.escola_id", "{\"type\":\"integer\"}");

    private static JsonNode raiz;

    @BeforeAll
    static void lerOpenApi() throws IOException {
        raiz = JSON.readTree(Path.of("..", "docs", "core-openapi.json").toFile());
    }

    // ---------------------------------------------------------------- campos

    @Test
    void cadaCampoLidoPeloPainelExisteNoOpenApiComTipoCompativel() {
        Map<Class<?>, String> raizes = new LinkedHashMap<>();
        raizes.put(AlunoCoreDto.class, SCHEMAS + "AlunoResource");
        raizes.put(VeiculoCoreDto.class, SCHEMAS + "VeiculoResource");
        raizes.put(LeitorCoreDto.class, SCHEMAS + "LeitorResource");
        raizes.put(EscolaCoreDto.class, SCHEMAS + "EscolaResource");
        raizes.put(DiaCalendarioCoreDto.class, SCHEMAS + "DiaCalendarioResource");
        raizes.put(PresencaCoreDto.class, SCHEMAS + "PresencaResource");
        // O item é anyOf (dia com marca ou sem aula); a primeira variante tem todos os campos tipados.
        raizes.put(FrequenciaDoAlunoCoreDto.class, "#/paths/~1v1~1alunos~1{aluno}~1frequencia/get/responses/200/content"
                + "/application~1json/schema/properties/data/items/anyOf/0");
        raizes.put(PosicaoCoreDto.class, "#" + POSICAO + "/properties/data");
        raizes.put(SituacaoCoreDto.class, "#/paths/~1v1~1situacao/get/responses/200/content/application~1json/schema"
                + "/properties/data");
        raizes.put(PaginaCore.Meta.class, "#/paths/~1v1~1alunos/get/responses/200/content/application~1json/schema"
                + "/properties/meta");

        List<String> erros = new ArrayList<>();
        Set<String> visitados = new HashSet<>();
        raizes.forEach((record, ref) -> {
            JsonNode schema = JSON.createObjectNode().put("$ref", ref);
            verificarRecord(record, schema, nomeDoSchema(schema, record.getSimpleName()), erros, visitados);
        });

        assertThat(erros).as("campos lidos pelo painel que não batem com o OpenAPI do CORE").isEmpty();
    }

    @Test
    void endpointsUsadosExistemNoOpenApi() {
        assertThat(ENDPOINTS).allSatisfy(caminho ->
                assertThat(raiz.path("paths").path(caminho).has("get")).as("GET %s no OpenAPI", caminho).isTrue());
    }

    @Test
    void correcoesApontamParaCamposQueExistem() {
        assertThat(CORRECOES.keySet()).allSatisfy(chave -> {
            String[] partes = chave.split("\\.");
            assertThat(raiz.at("/components/schemas/" + partes[0] + "/properties/" + partes[1]).isMissingNode())
                    .as("%s no OpenAPI", chave).isFalse();
        });
    }

    private void verificarRecord(Class<?> record, JsonNode schema, String nome, List<String> erros, Set<String> visitados) {
        JsonNode objeto = varianteObjeto(schema);
        if (objeto == null || !objeto.has("properties")) {
            erros.add(nome + ": o OpenAPI não descreve os campos que " + record.getSimpleName() + " lê");
            return;
        }
        if (!visitados.add(record.getName() + "@" + nome)) {
            return;
        }
        for (RecordComponent componente : record.getRecordComponents()) {
            String campo = snake(componente.getName());
            JsonNode propriedade = propriedade(nome, objeto, campo);
            if (propriedade == null) {
                erros.add(nome + "." + campo + ": não existe no OpenAPI (lido por " + record.getSimpleName() + ")");
                continue;
            }
            verificarTipo(componente.getGenericType(), propriedade, nome + "." + campo, erros, visitados);
        }
    }

    private void verificarTipo(Type tipo, JsonNode propriedade, String onde, List<String> erros, Set<String> visitados) {
        Set<String> tipos = tipos(propriedade);
        Class<?> bruto = (Class<?>) (tipo instanceof ParameterizedType p ? p.getRawType() : tipo);
        if (List.class.isAssignableFrom(bruto)) {
            JsonNode lista = varianteArray(propriedade);
            JsonNode itens = lista == null ? null : lista.get("items");
            if (lista == null) {
                erros.add(onde + ": o painel lê uma lista, o OpenAPI diz " + tipos);
            } else if (itens == null || itens.isEmpty()) {
                erros.add(onde + ": o OpenAPI não descreve os itens da lista");
            } else {
                Type item = ((ParameterizedType) tipo).getActualTypeArguments()[0];
                verificarTipo(item, itens, onde + "[]", erros, visitados);
            }
        } else if (bruto.isRecord()) {
            if (!tipos.contains("object")) {
                erros.add(onde + ": o painel lê um objeto, o OpenAPI diz " + tipos);
            } else {
                verificarRecord(bruto, propriedade, nomeDoSchema(propriedade, onde), erros, visitados);
            }
        } else {
            String esperado = bruto == String.class ? "string"
                    : bruto == Long.class || bruto == Integer.class || bruto == int.class ? "integer"
                    : bruto == Double.class ? "number"
                    : bruto == Boolean.class ? "boolean" : bruto.getSimpleName();
            boolean compativel = tipos.contains(esperado) || ("number".equals(esperado) && tipos.contains("integer"));
            if (!compativel) {
                erros.add(onde + ": o painel lê " + esperado + ", o OpenAPI diz " + tipos);
            }
        }
    }

    // ---------------------------------------------------------------- stubs gerados do OpenAPI

    @Test
    void adaptadoresLeemOsStubsGeradosDoOpenApi() {
        stub("/api/v1/alunos", lista("/v1/alunos", "AlunoResource"));
        stub("/api/v1/alunos/1", exemplo(resposta("/v1/alunos/{aluno}"), "resposta"));
        stub("/api/v1/veiculos", lista("/v1/veiculos", "VeiculoResource"));
        stub("/api/v1/veiculos/1/posicao", exemplo(raiz.at(POSICAO), "resposta"));
        stub("/api/v1/leitores", exemplo(resposta("/v1/leitores"), "resposta"));
        stub("/api/v1/escolas", lista("/v1/escolas", "EscolaResource"));
        stub("/api/v1/escolas/1/calendario", exemplo(resposta("/v1/escolas/{escola}/calendario"), "resposta"));

        CoreFalso core = new CoreFalso(CORE.baseUrl());
        var alunos = new AlunosDoCore(core.cliente, core.dominios);
        var veiculos = new VeiculosDoCore(core.cliente);
        var leitores = new DispositivosDoCore(core.cliente, core.dominios);

        assertThat(alunos.listarTodos().valor().itens()).singleElement()
                .satisfies(a -> assertThat(a.matriculas()).singleElement()
                        .satisfies(m -> assertThat(m.escolaTurmaTurnoDescricao()).isNotBlank()));
        AlunoDto aluno = alunos.buscarPorId(1).valor();
        assertThat(aluno.matriculas()).hasSize(1);
        assertThat(aluno.registradoDispositivo()).isEqualTo("1");

        assertThat(veiculos.listarTodos().valor().itens()).hasSize(1);
        DadosVeiculoDto dados = veiculos.dados(1);
        assertThat(dados.localizacao()).isNotNull();
        assertThat(dados.capacidadeInformada()).isEqualTo(1);

        assertThat(leitores.listarTodos().valor().itens()).singleElement().satisfies((DispositivoFacialDto l) -> {
            assertThat(l.tipoDeUsoDispositivoId()).isEqualTo("veicular");
            assertThat(l.escolaLatitude()).isNotNull();
            assertThat(l.veiculoPrefixo()).isNotNull();
        });
        // O exemplo do OpenAPI tem um dia que cobra presença (booleanos verdadeiros, data fictícia).
        assertThat(new CalendarioEscolarDoCore(core.cliente).diasLetivos(2026))
                .hasValueSatisfying(dias -> assertThat(dias).hasSize(1));
        // Os valores de domínio do OpenAPI são todos conhecidos pelo painel.
        assertThat(core.pendencias.vistasNosUltimos(Duration.ofHours(1))).isEmpty();
    }

    private static void stub(String caminho, JsonNode corpo) {
        CORE.stubFor(get(urlPathEqualTo(caminho)).willReturn(okJson(corpo.toString())));
    }

    private static JsonNode resposta(String caminho) {
        return raiz.path("paths").path(caminho).path("get").path("responses").path("200").path("content")
                .path("application/json").path("schema");
    }

    /** Lista paginada: o OpenAPI não descreve os itens, então o item vem do Resource correspondente. */
    private static JsonNode lista(String caminho, String resource) {
        ObjectNode corpo = (ObjectNode) exemplo(resposta(caminho), "resposta");
        corpo.set("data", JSON.createArrayNode()
                .add(exemplo(JSON.createObjectNode().put("$ref", SCHEMAS + resource), resource)));
        return corpo;
    }

    /** Valor fictício que respeita o schema: primeiro valor do enum, ids 1, datas com fuso, booleanos verdadeiros. */
    static JsonNode exemplo(JsonNode schema, String nome) {
        JsonNodeFactory f = JsonNodeFactory.instance;
        if (schema.has("$ref")) {
            return exemplo(resolver(schema), nomeDoSchema(schema, nome));
        }
        if (schema.has("anyOf")) {
            JsonNode escolhida = schema.get("anyOf").get(0);
            for (JsonNode v : schema.get("anyOf")) {
                if (v.has("$ref") || v.has("properties")) {
                    escolhida = v;
                    break;
                }
            }
            return exemplo(escolhida, nome);
        }
        if (schema.has("properties")) {
            ObjectNode objeto = f.objectNode();
            schema.get("properties").fieldNames().forEachRemaining(campo ->
                    objeto.set(campo, exemplo(propriedade(nome, schema, campo), campo)));
            return objeto;
        }
        Set<String> tipos = tipos(schema);
        if (schema.has("enum")) {
            return schema.get("enum").get(0);
        }
        if (tipos.contains("array")) {
            ArrayNode lista = f.arrayNode();
            JsonNode itens = schema.get("items");
            if (itens != null && !itens.isEmpty()) {
                lista.add(exemplo(itens, nome));
            }
            return lista;
        }
        if (tipos.contains("integer")) {
            return f.numberNode(1);
        }
        if (tipos.contains("number")) {
            return f.numberNode(-29.9);
        }
        if (tipos.contains("boolean")) {
            return f.booleanNode(true);
        }
        if (tipos.contains("object")) {
            return f.objectNode();
        }
        String formato = schema.path("format").asText("");
        if ("date".equals(formato)) {
            return f.textNode("2026-12-05");
        }
        boolean dataHora = "date-time".equals(formato) || nome.startsWith("data") || nome.endsWith("_em")
                || nome.startsWith("ultima_");
        return f.textNode(dataHora ? "2026-12-05T10:00:00-03:00" : "Texto fictício");
    }

    // ---------------------------------------------------------------- leitura do OpenAPI

    private static JsonNode propriedade(String schema, JsonNode objeto, String campo) {
        JsonNode original = objeto.path("properties").get(campo);
        String correcao = CORRECOES.get(schema + "." + campo);
        if (original == null || correcao == null) {
            return original;
        }
        try {
            return JSON.readTree(correcao);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonNode resolver(JsonNode schema) {
        JsonNode atual = schema;
        while (atual.has("$ref")) {
            atual = raiz.at(atual.get("$ref").asText().substring(1));
        }
        return atual;
    }

    private static String nomeDoSchema(JsonNode schema, String padrao) {
        JsonNode ref = schema.has("$ref") ? schema.get("$ref") : null;
        if (ref == null && schema.has("anyOf")) {
            for (JsonNode v : schema.get("anyOf")) {
                if (v.has("$ref")) {
                    ref = v.get("$ref");
                }
            }
        }
        if (ref == null || !ref.asText().startsWith(SCHEMAS)) {
            return padrao;
        }
        return ref.asText().substring(SCHEMAS.length());
    }

    private static Set<String> tipos(JsonNode schema) {
        Set<String> tipos = new HashSet<>();
        if (schema.has("$ref")) {
            tipos.addAll(tipos(resolver(schema)));
            tipos.add("object");
            return tipos;
        }
        JsonNode tipo = schema.get("type");
        if (tipo != null && tipo.isTextual()) {
            tipos.add(tipo.asText());
        } else if (tipo != null) {
            tipo.forEach(t -> tipos.add(t.asText()));
        }
        if (schema.has("properties")) {
            tipos.add("object");
        }
        for (String combinacao : List.of("anyOf", "oneOf")) {
            schema.path(combinacao).forEach(v -> tipos.addAll(tipos(v)));
        }
        return tipos;
    }

    private static JsonNode varianteObjeto(JsonNode schema) {
        if (schema.has("$ref")) {
            return resolver(schema);
        }
        if (schema.has("properties")) {
            return schema;
        }
        for (JsonNode v : schema.path("anyOf")) {
            if (v.has("$ref") || v.has("properties")) {
                return resolver(v);
            }
        }
        return null;
    }

    private static JsonNode varianteArray(JsonNode schema) {
        JsonNode resolvido = resolver(schema);
        Set<String> proprios = new HashSet<>();
        JsonNode tipo = resolvido.get("type");
        if (tipo != null && tipo.isTextual()) {
            proprios.add(tipo.asText());
        } else if (tipo != null) {
            tipo.forEach(t -> proprios.add(t.asText()));
        }
        if (proprios.contains("array")) {
            return resolvido;
        }
        for (JsonNode v : resolvido.path("anyOf")) {
            if (tipos(v).contains("array")) {
                return v;
            }
        }
        return null;
    }

    private static String snake(String nome) {
        return nome.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }
}
