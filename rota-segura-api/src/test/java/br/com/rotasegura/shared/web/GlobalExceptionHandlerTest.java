package br.com.rotasegura.shared.web;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.rotasegura.shared.erro.AcessoNegadoException;
import br.com.rotasegura.shared.erro.ApiExternaIndisponivelException;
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
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControllerDeTeste())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void apiExternaIndisponivelVira503ComProblemDetail() throws Exception {
        mvc.perform(get("/teste/indisponivel"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Fonte de dados indisponível"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.recurso").value("alunos"));
    }

    @Test
    void naoEncontradoVira404() throws Exception {
        mvc.perform(get("/teste/nao-encontrado"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:rota-segura:erro:nao-encontrado"));
    }

    @Test
    void naoEncontradoDoPainelNaoLevaCodigo() throws Exception {
        mvc.perform(get("/teste/nao-encontrado"))
                .andExpect(jsonPath("$.codigo").doesNotExist());
    }

    @Test
    void acessoNegadoDoCoreLevaOCodigoOriginal() throws Exception {
        mvc.perform(get("/teste/sem-permissao-core"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("sem_permissao"))
                .andExpect(jsonPath("$.detail").value("Sem permissão para esta escola."));
    }

    @Test
    void validacaoDoCoreVira422ComOsCampos() throws Exception {
        mvc.perform(get("/teste/validacao-core"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("urn:rota-segura:erro:validacao"))
                .andExpect(jsonPath("$.codigo").value("validacao"))
                .andExpect(jsonPath("$.campos.nome[0]").value("O nome é obrigatório."));
    }

    @Test
    void requisicaoInvalidaDoPainelContinua400() throws Exception {
        mvc.perform(get("/teste/requisicao-invalida"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos").doesNotExist());
    }

    @Test
    void naoAutenticadoNoCoreVira401() throws Exception {
        mvc.perform(get("/teste/nao-autenticado-core"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("nao_autenticado"));
    }

    @Test
    void limiteDeRequisicoesVira429ComRetryAfter() throws Exception {
        mvc.perform(get("/teste/limite"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "30"))
                .andExpect(jsonPath("$.aguardarSegundos").value(30))
                .andExpect(jsonPath("$.codigo").value("muitas_requisicoes"));
    }

    @Test
    void erroInesperadoVira500SemVazarAMensagem() throws Exception {
        mvc.perform(get("/teste/inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado."))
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

        @GetMapping("/teste/inesperado")
        String inesperado() {
            throw new IllegalStateException("segredo interno");
        }
    }
}
