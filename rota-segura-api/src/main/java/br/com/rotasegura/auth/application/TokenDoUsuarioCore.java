package br.com.rotasegura.auth.application;

import br.com.rotasegura.shared.integration.core.FornecedorDeTokenCore;
import br.com.rotasegura.shared.integration.core.TokenCore;
import br.com.rotasegura.shared.integration.core.TokenDeServicoCore;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Etapa 2: as chamadas ao CORE levam o token do usuário logado (já validado pelo JWKS), e o CORE responde conforme as
 * permissões e escolas dele. Sem usuário do CORE na requisição (tarefas em segundo plano, login antigo), cai no token
 * de serviço da Etapa 1 ({@code ROTA_CORE_TOKEN}).
 */
@Primary
@Component
public class TokenDoUsuarioCore implements FornecedorDeTokenCore {

    private final TokenDeServicoCore servico;

    public TokenDoUsuarioCore(TokenDeServicoCore servico) {
        this.servico = servico;
    }

    @Override
    public TokenCore tokenAtual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt && PonteDePerfisCore.ehDoCore(jwt)
                && jwt.getSubject() != null) {
            // Cache por usuário: o sub vem de um token com assinatura já conferida.
            return new TokenCore(jwt.getTokenValue(), "usuario:" + jwt.getSubject());
        }
        return servico.tokenAtual();
    }
}
