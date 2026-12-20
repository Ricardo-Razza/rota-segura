package br.com.ltgescolar.alunos.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;

/**
 * Cadastro de alunos, da PoC ({@link AlunosDaPoc}) ou do CORE ({@link AlunosDoCore}), conforme
 * {@code ltgescolar.fonte.alunos}. Os dois entregam o mesmo formato ({@link AlunoDto}).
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
