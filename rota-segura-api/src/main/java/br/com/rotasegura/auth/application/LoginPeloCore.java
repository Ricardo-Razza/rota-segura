package br.com.rotasegura.auth.application;

import br.com.rotasegura.auth.application.AuthExceptions.CredenciaisInvalidasException;
import br.com.rotasegura.auth.application.AuthExceptions.MuitasTentativasException;
import br.com.rotasegura.auth.application.AuthExceptions.RefreshInvalidoException;
import br.com.rotasegura.auth.domain.AcaoAuditoria;
import br.com.rotasegura.auth.domain.Escopo;
import br.com.rotasegura.shared.integration.core.AuthDoCore;
import br.com.rotasegura.shared.integration.core.AuthDoCore.SessaoCore;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

/**
 * Login pelo CORE através do BFF (decisão de 2026-12-05): o painel não guarda senha nem refresh em banco. O token de
 * acesso devolvido passa pelo mesmo {@link JwtDecoder} das requisições (assinatura pelo JWKS) antes de ser aceito.
 */
@Service
public class LoginPeloCore {

    private final AuthDoCore core;
    private final JwtDecoder decoder;
    private final AuditoriaService auditoria;

    public LoginPeloCore(AuthDoCore core, JwtDecoder decoder, AuditoriaService auditoria) {
        this.core = core;
        this.decoder = decoder;
        this.auditoria = auditoria;
    }

    /** Sessão aberta no CORE e quem é o usuário (escopo e nome). */
    public record SessaoDoCore(String accessToken, long expiraEmSegundos, String refreshToken, Escopo escopo,
                               String nome, List<String> permissoes) {
        @Override
        public String toString() {
            return "SessaoDoCore[usuarioId=" + escopo.usuarioId() + "]";
        }
    }

    public SessaoDoCore login(String email, String senha) {
        SessaoCore sessao;
        try {
            sessao = core.entrar(email.trim(), senha);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                throw new MuitasTentativasException();
            }
            auditoria.registrarPara(null, AcaoAuditoria.LOGIN_FALHA);
            throw new CredenciaisInvalidasException();
        }
        SessaoDoCore aberta = abrir(sessao);
        auditoria.registrarPara(aberta.escopo().usuarioId(), AcaoAuditoria.LOGIN);
        return aberta;
    }

    /** Qualquer recusa do CORE (refresh vencido, revogado ou reutilizado) manda o usuário para o login. */
    public SessaoDoCore renovar(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new RefreshInvalidoException();
        }
        try {
            return abrir(core.renovar(refreshToken));
        } catch (HttpClientErrorException e) {
            throw new RefreshInvalidoException();
        }
    }

    public void sair(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            core.sair(refreshToken);
        }
    }

    /** Nome do usuário do token atual, pelo {@code /me} do CORE. */
    public String nome(Jwt jwt) {
        return core.nome(jwt.getTokenValue());
    }

    private SessaoDoCore abrir(SessaoCore sessao) {
        Jwt jwt = decoder.decode(sessao.accessToken());
        return new SessaoDoCore(sessao.accessToken(), sessao.expiraEmSegundos(), sessao.refreshToken(),
                EscopoService.de(jwt), core.nome(sessao.accessToken()), PonteDePerfisCore.permissoes(jwt));
    }
}
