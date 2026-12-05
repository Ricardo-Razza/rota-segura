import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { ToastService } from '../toast/toast.service';

/** Marque a requisição com este contexto quando a própria tela já mostra o erro (ex.: login, cards). */
export const SEM_TOAST_DE_ERRO = new HttpContextToken<boolean>(() => false);

/**
 * Erro no formato do contrato da API v1, o mesmo do CORE e do backend do painel:
 * `{"erro":{"codigo","mensagem","campos"}}`.
 */
export interface ErroDaApi {
  /** Código estável em snake_case (ex.: `nao_encontrado`, `validacao`, `sem_permissao`). */
  codigo: string;
  mensagem: string;
  /** Mensagens por campo, só em erro de validação (422). */
  campos?: Record<string, string[]>;
}

/** Lê o corpo `{"erro":{...}}` da resposta; `null` se não houver (falha de rede, corpo vazio ou outro formato). */
export function erroDaApi(erro: HttpErrorResponse): ErroDaApi | null {
  const corpo = (erro.error as { erro?: unknown } | null)?.erro;
  if (!corpo || typeof corpo !== 'object') {
    return null;
  }
  const { codigo, mensagem, campos } = corpo as Record<string, unknown>;
  if (typeof codigo !== 'string' || typeof mensagem !== 'string') {
    return null;
  }
  return { codigo, mensagem, campos: lerCampos(campos) };
}

/** Mensagens por campo de um erro de validação, para marcar cada campo do formulário. Vazio se não houver. */
export function camposComErro(erro: HttpErrorResponse): Record<string, string[]> {
  return erroDaApi(erro)?.campos ?? {};
}

function lerCampos(campos: unknown): Record<string, string[]> | undefined {
  if (!campos || typeof campos !== 'object') {
    return undefined;
  }
  const lidos: Record<string, string[]> = {};
  for (const [campo, mensagens] of Object.entries(campos)) {
    const lista = Array.isArray(mensagens) ? mensagens : [mensagens];
    lidos[campo] = lista.filter((m): m is string => typeof m === 'string');
  }
  return lidos;
}

/** Texto para o usuário a partir da resposta de erro. */
export function mensagemDeErro(erro: HttpErrorResponse): string {
  if (erro.status === 0) {
    return 'Sem conexão com o servidor. Verifique sua rede e tente de novo.';
  }
  const mensagem = erroDaApi(erro)?.mensagem;
  if (mensagem?.trim()) {
    return mensagem;
  }
  switch (erro.status) {
    case 403:
      return 'Você não tem permissão para esta operação.';
    case 404:
      return 'Registro não encontrado.';
    case 409:
      return 'A operação conflita com o estado atual. Atualize a tela e tente de novo.';
    case 422:
      return 'Há campos inválidos. Confira o formulário.';
    case 429:
      return 'Muitas tentativas. Aguarde e tente de novo.';
    case 503:
      return 'A fonte de dados está indisponível no momento.';
    default:
      return 'Ocorreu um erro inesperado.';
  }
}

/** Mostra um toast para erros de API. O 401 fica com o interceptor de autenticação. */
export const erroInterceptor: HttpInterceptorFn = (req, next) => {
  const toasts = inject(ToastService);
  return next(req).pipe(
    catchError((erro: unknown) => {
      if (
        erro instanceof HttpErrorResponse &&
        erro.status !== 401 &&
        !req.context.get(SEM_TOAST_DE_ERRO)
      ) {
        toasts.erro(mensagemDeErro(erro));
      }
      return throwError(() => erro);
    }),
  );
};
