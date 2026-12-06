package br.com.rotasegura.alunos.integration;

import br.com.rotasegura.shared.integration.ColecaoPaginada;
import br.com.rotasegura.shared.integration.ResultadoCache;

/**
 * Cadastro de alunos, da PoC ({@link AlunosDaPoc}) ou do CORE ({@link AlunosDoCore}), conforme
 * {@code rota-segura.fonte.alunos}. Os dois entregam o mesmo formato ({@link AlunoDto}).
 */
public interface FonteDeAlunos {

    ResultadoCache<ColecaoPaginada<AlunoDto>> listarTodos();

    ResultadoCache<AlunoDto> buscarPorId(long id);

    /**
     * Pede à fonte que sincronize o cadastro.
     *
     * @return status HTTP devolvido pela fonte
     */
    int sincronizar();
}
