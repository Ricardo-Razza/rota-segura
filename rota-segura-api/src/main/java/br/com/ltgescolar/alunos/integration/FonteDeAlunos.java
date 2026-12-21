package br.com.ltgescolar.alunos.integration;

import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;

/** Cadastro de alunos, lido da API v1 do CORE ({@link AlunosDoCore}) no formato do painel ({@link AlunoDto}). */
public interface FonteDeAlunos {

    ResultadoCache<ColecaoPaginada<AlunoDto>> listarTodos();

    ResultadoCache<AlunoDto> buscarPorId(long id);
}
