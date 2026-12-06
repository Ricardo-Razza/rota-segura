package br.com.rotasegura.auth.domain;

import java.util.List;

/** Perfis de acesso do painel. */
public enum Perfil {
    ADMIN,
    GESTAO,
    SECRETARIA,
    /** Vê apenas as escolas vinculadas ao usuário. */
    DIRETOR,
    /** Vê apenas os veículos vinculados ao usuário. */
    MONITOR;

    /**
     * Permissões no formato do CORE para quem entra pelo login antigo, para o front usar um modelo só. Espelham os
     * perfis do CORE (admin_rede, gestor_escolar, monitor_onibus). Sai com o login antigo.
     */
    public List<String> permissoes() {
        return switch (this) {
            case ADMIN, GESTAO, SECRETARIA -> List.of("alunos.dados_sensiveis", "alunos.editar", "alunos.ver",
                    "escolas.ver", "frequencia.ajustar", "frequencia.ver", "notificacoes.ver", "operacao.ver",
                    "transporte.ver");
            case DIRETOR -> List.of("alunos.ver", "escolas.ver", "frequencia.ajustar", "frequencia.ver",
                    "notificacoes.ver", "transporte.ver");
            case MONITOR -> List.of("alunos.ver", "escolas.ver", "transporte.ver");
        };
    }

    /** Perfis sem restrição de escola ou veículo. */
    public boolean escopoGlobal() {
        return this == ADMIN || this == GESTAO || this == SECRETARIA;
    }

    /** Quem pode ver o contato de um responsável sem máscara (sempre com auditoria). */
    public boolean podeRevelarContato() {
        return this != MONITOR;
    }

    /** Indicadores sensíveis agregados (regra 6 do CLAUDE.md). */
    public boolean podeVerIndicadoresSensiveis() {
        return this == GESTAO || this == SECRETARIA;
    }
}
