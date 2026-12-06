package br.com.rotasegura.shared.integration.core;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Etapa 1: todas as chamadas ao CORE usam o mesmo token de serviço ({@code ROTA_CORE_TOKEN}), porque o login
 * ainda é o próprio do painel. Sai na Etapa 2, quando o token do usuário logado passa a ser repassado.
 * Como o token é um só, o cache também é um só (identidade fixa).
 */
@Component
public class TokenDeServicoCore implements FornecedorDeTokenCore {

    static final String IDENTIDADE = "servico";

    private final ClienteCoreProperties props;

    public TokenDeServicoCore(ClienteCoreProperties props) {
        this.props = props;
    }

    @Override
    public TokenCore tokenAtual() {
        String token = props.tokenServico();
        if (!StringUtils.hasText(token)) {
            throw new CoreSemTokenException("Token do CORE não configurado (ROTA_CORE_TOKEN).");
        }
        token = token.strip();
        if (token.regionMatches(true, 0, "Bearer ", 0, 7)) {
            token = token.substring(7).strip();
        }
        return new TokenCore(token, IDENTIDADE, true);
    }
}
