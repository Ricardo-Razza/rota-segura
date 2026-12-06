package br.com.rotasegura.auth.web;

import br.com.rotasegura.auth.domain.Escopo;
import br.com.rotasegura.auth.domain.Perfil;
import br.com.rotasegura.auth.domain.Usuario;
import java.util.List;

/** Dados do usuário do painel para o frontend (menu, rodapé e guardas de rota). */
public record UsuarioResponse(Long id, String nome, Perfil perfil, List<Long> escolas, List<Long> veiculos,
                              boolean podeRevelarContato, boolean podeVerIndicadoresSensiveis,
                              List<String> permissoes) {

    /** Usuário do CORE: escopo e permissões do token, nome do /me. O CORE não liga usuário a veículo. */
    static UsuarioResponse de(Escopo escopo, String nome, List<String> permissoes) {
        return new UsuarioResponse(escopo.usuarioId(), nome, escopo.perfil(), escopo.escolas().stream().sorted().toList(),
                List.of(), escopo.perfil().podeRevelarContato(), escopo.perfil().podeVerIndicadoresSensiveis(),
                permissoes.stream().sorted().toList());
    }

    static UsuarioResponse de(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getPerfil(),
                usuario.getEscolas().stream().sorted().toList(),
                usuario.getVeiculos().stream().sorted().toList(),
                usuario.getPerfil().podeRevelarContato(),
                usuario.getPerfil().podeVerIndicadoresSensiveis(),
                usuario.getPerfil().permissoes());
    }
}
