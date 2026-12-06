package br.com.rotasegura.cadastros.application;

import br.com.rotasegura.auth.application.PonteDePerfisCore;
import br.com.rotasegura.shared.erro.AcessoNegadoException;
import br.com.rotasegura.shared.erro.RecursoNaoEncontradoException;
import br.com.rotasegura.shared.erro.RequisicaoInvalidaException;
import java.util.Map;
import br.com.rotasegura.shared.integration.core.RepasseCore;
import br.com.rotasegura.shared.integration.core.RepasseCore.RespostaCore;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

/**
 * Telas de cadastro (usuários, escolas, turmas, calendário, alunos, matrículas, responsáveis e leitores) falam com o
 * CORE por aqui. O BFF não remodela esses dados: só limita o que passa (lista fechada de recursos e métodos) e usa o
 * token do usuário, nunca o de serviço, para o CORE aplicar as permissões e registrar quem fez.
 */
@Service
public class RepasseAoCore {

    /** Primeiro segmento aceito: só os recursos que as telas usam. */
    private static final Set<String> RECURSOS = Set.of("usuarios", "perfis", "escolas", "turmas", "calendario",
            "alunos", "matriculas", "responsaveis", "leitores", "veiculos");
    private static final Set<HttpMethod> METODOS = Set.of(HttpMethod.GET, HttpMethod.POST, HttpMethod.PATCH,
            HttpMethod.DELETE);
    /** Segmentos só com letras minúsculas, dígitos, hífen e sublinhado: sem "..", sem barra dupla, sem encoding. */
    private static final Pattern CAMINHO = Pattern.compile("^(/[a-z0-9_-]+)+$");
    /** Query string já codificada pelo navegador; sem espaço nem caractere de controle. */
    private static final Pattern CONSULTA = Pattern.compile("^[A-Za-z0-9_.~%=&+\\-\\[\\]]*$");

    /** Maior corpo aceito (a foto de cadastro é o maior caso). */
    static final int MAIOR_CORPO = 5 * 1024 * 1024;

    private final RepasseCore core;

    public RepasseAoCore(RepasseCore core) {
        this.core = core;
    }

    /** A resposta do CORE como veio (status, tipo e corpo). */
    public ResponseEntity<byte[]> repassar(Jwt jwt, HttpMethod metodo, String caminho, String consulta, MediaType tipo,
                                           byte[] corpo) {
        if (!PonteDePerfisCore.ehDoCore(jwt)) {
            throw new AcessoNegadoException("Sua sessão expirou para os cadastros. Saia e entre de novo.", "login_core_necessario");
        }
        if (!METODOS.contains(metodo) || !aceito(caminho) || (consulta != null && !CONSULTA.matcher(consulta).matches())) {
            throw new RecursoNaoEncontradoException("Rota de cadastro inexistente.", "nao_encontrado");
        }
        if (corpo != null && corpo.length > MAIOR_CORPO) {
            throw new RequisicaoInvalidaException("Arquivo grande demais (máximo de 5 MB).", "corpo_grande", Map.of());
        }
        RespostaCore resposta = core.repassar(metodo, caminho, consulta, tipo, corpo, jwt.getTokenValue());
        ResponseEntity.BodyBuilder saida = ResponseEntity.status(resposta.status());
        if (resposta.tipo() != null) {
            saida.contentType(resposta.tipo());
        }
        return saida.body(resposta.corpo());
    }

    static boolean aceito(String caminho) {
        return caminho != null && CAMINHO.matcher(caminho).matches()
                && RECURSOS.contains(caminho.substring(1).split("/", 2)[0]);
    }
}
