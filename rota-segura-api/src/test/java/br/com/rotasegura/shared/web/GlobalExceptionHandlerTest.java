package br.com.rotasegura.shared.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.rotasegura.shared.erro.AcessoNegadoException;
import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
import br.com.rotasegura.shared.erro.ConflitoException;
import br.com.rotasegura.shared.erro.LimiteDeRequisicoesException;
import br.com.rotasegura.shared.erro.NaoAutenticadoException;
import br.com.rotasegura.shared.erro.RecursoNaoEncontradoException;
import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Todas as respostas de erro saem no formato do contrato: {@code {"erro":{"codigo","mensagem","campos"}}}. */
class GlobalExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControllerDeTeste())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void apiExternaIndisponivelVira503() throws Exception {
        mvc.perform(get("/teste/indisponivel"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.erro.codigo").value("fonte_indisponivel"))
                .andExpect(jsonPath("$.erro.mensagem").isNotEmpty())
                .andExpect(jsonPath("$.erro.campos").doesNotExist());
    }

    @Test
    void naoEncontradoDoPainelVira404ComCodigoPadrao() throws Exception {
        mvc.perform(get("/teste/nao-encontrado"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro.codigo").value("nao_encontrado"))
                .andExpect(jsonPath("$.erro.mensagem").value("Recurso alunos com id 99 não encontrado"));
    }

    @Test
    void acessoNegadoDoCoreLevaOCodigoOriginal() throws Exception {
        mvc.perform(get("/teste/sem-permissao-core"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro.codigo").value("sem_permissao"))
                .andExpect(jsonPath("$.erro.mensagem").value("Sem permissão para esta escola."));
    }

    @Test
    void acessoNegadoDoPainelUsaCodigoPadrao() throws Exception {
        mvc.perform(get("/teste/fora-do-escopo"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro.codigo").value("acesso_negado"));
    }

    @Test
    void conflitoVira409() throws Exception {
        mvc.perform(get("/teste/conflito"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro.codigo").value("conflito"));
    }

    @Test
    void validacaoDoCoreVira422ComOsCampos() throws Exception {
        mvc.perform(get("/teste/validacao-core"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.erro.codigo").value("validacao"))
                .andExpect(jsonPath("$.erro.campos.nome[0]").value("O nome é obrigatório."));
    }

    @Test
    void requisicaoInvalidaDoPainelContinua400SemCampos() throws Exception {
        mvc.perform(get("/teste/requisicao-invalida"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro.codigo").value("requisicao_invalida"))
                .andExpect(jsonPath("$.erro.mensagem").value("Período longo demais."))
                .andExpect(jsonPath("$.erro.campos").doesNotExist());
    }

    @Test
    void naoAutenticadoNoCoreVira401() throws Exception {
        mvc.perform(get("/teste/nao-autenticado-core"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro.codigo").value("nao_autenticado"));
    }

    @Test
    void limiteDeRequisicoesVira429ComRetryAfter() throws Exception {
        mvc.perform(get("/teste/limite"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(jsonPath("$.erro.codigo").value("muitas_requisicoes"));
    }

    @Test
    void erroDoProprioSpringTambemSaiNoFormatoDoContratoEmPortugues() throws Exception {
        mvc.perform(get("/teste/numero").param("valor", "nao-e-numero-12345"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro.codigo").value("requisicao_invalida"))
                .andExpect(jsonPath("$.erro.mensagem").value("Requisição inválida. Confira os parâmetros enviados."))
                .andExpect(content().string(not(containsString("nao-e-numero-12345"))));
        mvc.perform(post("/teste/numero"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.erro.codigo").value("metodo_nao_permitido"));
    }

    @Test
    void erroInesperadoVira500SemVazarAMensagem() throws Exception {
        mvc.perform(get("/teste/inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.erro.codigo").value("erro_interno"))
                .andExpect(jsonPath("$.erro.mensagem").value("Ocorreu um erro inesperado."))
                .andExpect(content().string(not(containsString("segredo"))));
    }

    @RestController
    static class ControllerDeTeste {

        @GetMapping("/teste/indisponivel")
        String indisponivel() {
            throw new ApiExternaIndisponivelException("alunos", new IllegalStateException("falha"));
        }

        @GetMapping("/teste/nao-encontrado")
        String naoEncontrado() {
            throw new RecursoNaoEncontradoException("alunos", 99);
        }

        @GetMapping("/teste/sem-permissao-core")
        String semPermissaoCore() {
            throw new AcessoNegadoException("Sem permissão para esta escola.", "sem_permissao");
        }

        @GetMapping("/teste/fora-do-escopo")
        String foraDoEscopo() {
            throw new AcessoNegadoException("Escola fora do seu escopo.");
        }

        @GetMapping("/teste/conflito")
        String conflito() {
            throw new ConflitoException("Sincronização já em andamento.");
        }

        @GetMapping("/teste/validacao-core")
        String validacaoCore() {
            throw new RequisicaoInvalidaException("Há campos inválidos.", "validacao",
                    Map.of("nome", List.of("O nome é obrigatório.")));
        }

        @GetMapping("/teste/requisicao-invalida")
        String requisicaoInvalida() {
            throw new RequisicaoInvalidaException("Período longo demais.");
        }

        @GetMapping("/teste/nao-autenticado-core")
        String naoAutenticadoCore() {
            throw new NaoAutenticadoException("Faça login para continuar.", "nao_autenticado");
        }

        @GetMapping("/teste/limite")
        String limite() {
            throw new LimiteDeRequisicoesException("Aguarde.", "muitas_requisicoes", Duration.ofSeconds(30));
        }

        @GetMapping("/teste/numero")
        String numero(@RequestParam int valor) {
            return String.valueOf(valor);
        }

        @GetMapping("/teste/inesperado")
        String inesperado() {
            throw new IllegalStateException("segredo interno");
        }
    }
}
