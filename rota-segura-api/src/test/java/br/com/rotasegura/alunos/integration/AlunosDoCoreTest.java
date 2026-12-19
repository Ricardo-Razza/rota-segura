package br.com.rotasegura.alunos.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import br.com.rotasegura.shared.integration.core.CoreFalso;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/** {@link AlunosDoCore} contra um CORE falso. Todos os dados são fictícios. */
class AlunosDoCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final String TURMA = """
            {"id":31,"escola_id":3,"escola":{"id":3,"nome":"Escola Fictícia Sol"},"serie":"5º ano",
             "descricao":"5º A","turno":{"id":1,"nome":"%s"},"ano_letivo":2026,"situacao":"em_andamento"}""";

    private CoreFalso core;
    private AlunosDoCore alunos;

    @BeforeEach
    void montar() {
        core = new CoreFalso(CORE.baseUrl());
        alunos = new AlunosDoCore(core.cliente, core.dominios);
    }

    @Test
    void listaViraOFormatoDoPainelComAMatriculaVigente() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/alunos")).willReturn(okJson("""
                {"data":[
                  {"id":101,"nome":"Aluno Fictício Um","situacao":"ativo","cpf":"000.000.000-00",
                   "data_nascimento":"2016-03-01","tem_foto":false,
                   "matricula_vigente":{"id":7,"aluno_id":101,"turma":%s,"vigente":true}},
                  {"id":102,"nome":"Aluno Fictício Dois","situacao":"ativo","matricula_vigente":null}
                ],"meta":{"page":1,"per_page":100,"total":2}}""".formatted(TURMA.formatted("matutino")))));

        var resultado = alunos.listarTodos();

        assertThat(resultado.desatualizado()).isFalse();
        assertThat(resultado.valor().itens()).hasSize(2);
        // Na lista o CORE não manda os responsáveis: fica nulo ("não sabe"), e o perfil usa o índice.
        assertThat(resultado.valor().itens().get(0).responsaveis()).isNull();
        AlunoDto um = resultado.valor().itens().get(0);
        assertThat(um.id()).isEqualTo("101");
        assertThat(um.nome()).isEqualTo("Aluno Fictício Um");
        // Na lista o CORE não informa a biometria: fica "não sabe", não "não tem".
        assertThat(um.registradoDispositivo()).isNull();
        assertThat(um.matriculas()).singleElement().satisfies(m -> {
            assertThat(m.escolaTurmaId()).isEqualTo("31");
            assertThat(m.escolaTurmaDescricaoTurma()).isEqualTo("5º A");
            assertThat(m.escolaTurmaTurmaDescricao()).isEqualTo("5º ano");
            assertThat(m.escolaTurmaAnoLetivo()).isEqualTo("2026");
            assertThat(m.escolaTurmaEscolaNome()).isEqualTo("Escola Fictícia Sol");
            assertThat(m.escolaTurmaEscolaId()).isEqualTo("3");
            assertThat(m.escolaTurmaTurnoDescricao()).isEqualTo("Matutino");
        });
        assertThat(resultado.valor().itens().get(1).matriculas()).isEmpty();
        CORE.verify(getRequestedFor(urlPathEqualTo("/api/v1/alunos"))
                .withHeader("Authorization", equalTo("Bearer token-de-servico-ficticio")));
    }

    @Test
    void detalheTrazTodasAsMatriculasEABiometria() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/alunos/101")).willReturn(okJson("""
                {"data":{"id":101,"nome":"Aluno Fictício Um","situacao":"ativo","foto_url":"https://core.invalid/f/1",
                 "matriculas":[{"id":7,"turma":%s,"vigente":true},{"id":6,"turma":[],"vigente":false}],
                 "leitores":[{"leitor_id":5,"enviado":false},{"leitor_id":9,"enviado":true}],
                 "responsaveis":[{"responsavel_id":40,"nome":"Responsável Fictício","parentesco":"mae","principal":true,
                   "autorizado_retirar":true,"tem_telefone":true,"cpf":null,"telefone":null,"email":null}]}}"""
                .formatted(TURMA.formatted("vespertino")))));

        AlunoDto aluno = alunos.buscarPorId(101).valor();

        assertThat(aluno.imagem()).isEqualTo("https://core.invalid/f/1");
        assertThat(aluno.registradoDispositivo()).isEqualTo("1");
        assertThat(aluno.responsaveis()).containsExactly(new AlunoDto.ResponsavelDoCadastro(40, "Responsável Fictício"));
        // Matrícula sem turma (o CORE manda [] sem a relação) é ignorada.
        assertThat(aluno.matriculas()).singleElement()
                .satisfies(m -> assertThat(m.escolaTurmaTurnoDescricao()).isEqualTo("Vespertino"));
    }

    @Test
    void cadaAberturaDaFichaTrazOLinkDaFotoNovo() {
        // O link da foto vence em minutos: guardado no cache, a foto passaria a dar 403.
        CORE.stubFor(get(urlPathEqualTo("/api/v1/alunos/104")).willReturn(okJson(comFoto("antigo"))));
        assertThat(alunos.buscarPorId(104).valor().imagem()).endsWith("antigo");

        CORE.stubFor(get(urlPathEqualTo("/api/v1/alunos/104")).willReturn(okJson(comFoto("novo"))));
        assertThat(alunos.buscarPorId(104).valor().imagem()).endsWith("novo");

        CORE.stubFor(get(urlPathEqualTo("/api/v1/alunos/104")).willReturn(aResponse().withStatus(503)));
        var semCore = alunos.buscarPorId(104);
        assertThat(semCore.desatualizado()).isTrue();
        assertThat(semCore.valor().nome()).isEqualTo("Aluno Fictício Quatro");
        assertThat(semCore.valor().imagem()).as("link guardado pode ter vencido").isNull();
    }

    private static String comFoto(String assinatura) {
        return """
                {"data":{"id":104,"nome":"Aluno Fictício Quatro","situacao":"ativo","matriculas":[],"leitores":[],
                 "foto_url":"https://core.invalid/api/v1/alunos/104/foto?signature=%s"}}""".formatted(assinatura);
    }

    @Test
    void turnoDesconhecidoNaoEhAdivinhadoEViraPendencia() {
        CORE.stubFor(get(urlPathEqualTo("/api/v1/alunos/103")).willReturn(okJson("""
                {"data":{"id":103,"nome":"Aluno Fictício Três","situacao":"ativo",
                 "matriculas":[{"id":8,"turma":%s,"vigente":true}],"leitores":[]}}"""
                .formatted(TURMA.formatted("madrugada")))));

        AlunoDto aluno = alunos.buscarPorId(103).valor();

        assertThat(aluno.registradoDispositivo()).isEqualTo("0");
        assertThat(aluno.matriculas()).singleElement()
                .satisfies(m -> assertThat(m.escolaTurmaTurnoDescricao()).isNull());
        assertThat(core.pendencias.vistasNosUltimos(Duration.ofHours(1)))
                .singleElement().satisfies(p -> assertThat(p.valor()).isEqualTo("madrugada"));
    }

    @Test
    void naoHaSincronizacaoComOCore() {
        assertThatThrownBy(() -> alunos.sincronizar())
                .isInstanceOf(RequisicaoInvalidaException.class)
                .hasMessageContaining("não é preciso sincronizar");
    }
}
