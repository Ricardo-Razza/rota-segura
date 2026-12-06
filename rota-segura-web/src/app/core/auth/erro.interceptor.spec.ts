import { HttpErrorResponse } from '@angular/common/http';
import { camposComErro, erroDaApi, mensagemDeErro } from './erro.interceptor';

/** Leitura do formato de erro do contrato: `{"erro":{"codigo","mensagem","campos"}}`. Dados fictícios. */
describe('formato de erro do contrato', () => {
  const resposta = (status: number, error: unknown) => new HttpErrorResponse({ status, error });

  it('lê código, mensagem e campos', () => {
    const erro = resposta(422, {
      erro: {
        codigo: 'validacao',
        mensagem: 'Há campos inválidos.',
        campos: { nome: ['O nome é obrigatório.'], inep: 'O INEP deve ter 8 dígitos.' },
      },
    });

    expect(erroDaApi(erro)).toEqual({
      codigo: 'validacao',
      mensagem: 'Há campos inválidos.',
      campos: { nome: ['O nome é obrigatório.'], inep: ['O INEP deve ter 8 dígitos.'] },
    });
    expect(camposComErro(erro)).toEqual({
      nome: ['O nome é obrigatório.'],
      inep: ['O INEP deve ter 8 dígitos.'],
    });
    expect(mensagemDeErro(erro)).toBe('Há campos inválidos.');
  });

  it('erro sem campos não inventa campos', () => {
    const erro = resposta(404, { erro: { codigo: 'nao_encontrado', mensagem: 'Não encontrado.' } });

    expect(erroDaApi(erro)?.campos).toBeUndefined();
    expect(camposComErro(erro)).toEqual({});
    expect(mensagemDeErro(erro)).toBe('Não encontrado.');
  });

  it('corpo em outro formato, vazio ou incompleto usa a mensagem padrão do status', () => {
    expect(erroDaApi(resposta(503, { detail: 'formato antigo' }))).toBeNull();
    expect(mensagemDeErro(resposta(503, { detail: 'formato antigo' }))).toBe(
      'A fonte de dados está indisponível no momento.',
    );
    expect(erroDaApi(resposta(409, null))).toBeNull();
    expect(mensagemDeErro(resposta(409, null))).toBe(
      'A operação conflita com o estado atual. Atualize a tela e tente de novo.',
    );
    expect(erroDaApi(resposta(422, { erro: { codigo: 'validacao' } }))).toBeNull();
    expect(mensagemDeErro(resposta(422, { erro: { codigo: 'validacao', mensagem: '  ' } }))).toBe(
      'Há campos inválidos. Confira o formulário.',
    );
    expect(mensagemDeErro(resposta(500, 'texto qualquer'))).toBe('Ocorreu um erro inesperado.');
  });

  it('falha de rede tem mensagem própria', () => {
    expect(mensagemDeErro(resposta(0, null))).toBe(
      'Sem conexão com o servidor. Verifique sua rede e tente de novo.',
    );
  });
});
