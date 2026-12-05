package br.com.rotasegura.cadastros.web;

import br.com.rotasegura.cadastros.application.RepasseAoCore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/v1/core/**}: telas de cadastro sobre a API v1 do CORE, no formato do CORE (snake_case, envelope
 * {@code data}/{@code meta}, erro {@code {"erro":{...}}}). Ver {@link RepasseAoCore}.
 */
@RestController
public class CadastrosController {

    static final String PREFIXO = "/api/v1/core";

    private final RepasseAoCore repasse;

    public CadastrosController(RepasseAoCore repasse) {
        this.repasse = repasse;
    }

    @RequestMapping(PREFIXO + "/**")
    ResponseEntity<byte[]> repassar(@AuthenticationPrincipal Jwt jwt, HttpServletRequest request,
                                    @RequestBody(required = false) byte[] corpo) {
        String caminho = request.getRequestURI().substring(request.getContextPath().length() + PREFIXO.length());
        MediaType tipo = request.getContentType() == null ? null : MediaType.parseMediaType(request.getContentType());
        return repasse.repassar(jwt, HttpMethod.valueOf(request.getMethod()), caminho, request.getQueryString(), tipo,
                corpo);
    }
}
