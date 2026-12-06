package br.com.rotasegura.auth.domain;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * O que o usuário autenticado pode ver.
 * ADMIN, GESTAO e SECRETARIA veem tudo; DIRETOR só suas escolas; MONITOR só seus veículos.
 */
/** @param monitorPorEscola monitor vindo do CORE (ponte de perfis), que liga o monitor a escolas, não a veículos */
public record Escopo(Long usuarioId, Perfil perfil, Set<Long> escolas, Set<Long> veiculos, boolean monitorPorEscola) {

    public Escopo {
        escolas = escolas == null ? Set.of() : Set.copyOf(escolas);
        veiculos = veiculos == null ? Set.of() : Set.copyOf(veiculos);
    }

    public Escopo(Long usuarioId, Perfil perfil, Set<Long> escolas, Set<Long> veiculos) {
        this(usuarioId, perfil, escolas, veiculos, false);
    }

    /** Escopo das tarefas em segundo plano (avaliação de alertas, tempo real): vê tudo, sem usuário. */
    public static Escopo sistema() {
        return new Escopo(null, Perfil.ADMIN, Set.of(), Set.of());
    }

    public boolean podeVerEscola(Long escolaId) {
        if (perfil.escopoGlobal()) {
            return true;
        }
        return (perfil == Perfil.DIRETOR || porEscola()) && escolaId != null && escolas.contains(escolaId);
    }

    public boolean podeVerVeiculo(Long veiculoId) {
        if (perfil.escopoGlobal()) {
            return true;
        }
        return perfil == Perfil.MONITOR && !porEscola() && veiculoId != null && veiculos.contains(veiculoId);
    }

    /** Monitor do CORE: restrito às escolas, como o diretor, e sem veículo avulso. */
    private boolean porEscola() {
        return perfil == Perfil.MONITOR && monitorPorEscola;
    }

    /**
     * Mantém só os itens dentro do escopo. Para DIRETOR vale a escola do item; para MONITOR, o veículo.
     * Item sem escola/veículo informado nunca aparece para perfil restrito.
     */
    public <T> List<T> filtrar(Collection<T> itens, Function<T, Long> escolaDe, Function<T, Long> veiculoDe) {
        if (perfil.escopoGlobal()) {
            return List.copyOf(itens);
        }
        return itens.stream()
                .filter(item -> perfil == Perfil.DIRETOR || porEscola()
                        ? podeVerEscola(escolaDe.apply(item))
                        : podeVerVeiculo(veiculoDe.apply(item)))
                .toList();
    }
}
