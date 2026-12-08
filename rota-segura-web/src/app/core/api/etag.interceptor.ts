import {
  HttpErrorResponse,
  HttpEvent,
  HttpInterceptorFn,
  HttpRequest,
  HttpResponse,
} from '@angular/common/http';
import { Observable, catchError, of, tap, throwError } from 'rxjs';

/** Quantas respostas guardar por aba. Só na memória: dado de aluno nunca vai para o disco do navegador. */
const LIMITE = 60;

interface Guardada {
  etag: string;
  corpo: unknown;
}

/**
 * ETag manual para os GET da API. O servidor manda `Cache-Control: no-store` (computador público, dados de
 * menores), então o cache HTTP do navegador não ajuda; aqui a última resposta de cada endereço fica na
 * memória da aba e vai junto `If-None-Match`. Se nada mudou, o servidor responde 304 sem corpo e a tela
 * recebe o mesmo objeto de antes (sem baixar nem converter o JSON de novo).
 */
export function criarEtagInterceptor(): HttpInterceptorFn {
  const guardadas = new Map<string, Guardada>();

  return (req, next): Observable<HttpEvent<unknown>> => {
    if (!elegivel(req)) {
      return next(req);
    }
    const chave = req.urlWithParams;
    const anterior = guardadas.get(chave);
    const pedido = anterior ? req.clone({ setHeaders: { 'If-None-Match': anterior.etag } }) : req;

    return next(pedido).pipe(
      tap((evento) => {
        if (evento instanceof HttpResponse) {
          const etag = evento.headers.get('ETag');
          if (etag && evento.status === 200) {
            guardadas.delete(chave);
            guardadas.set(chave, { etag, corpo: evento.body });
            if (guardadas.size > LIMITE) {
              guardadas.delete(guardadas.keys().next().value!);
            }
          } else {
            guardadas.delete(chave);
          }
        }
      }),
      catchError((erro: unknown) => {
        if (erro instanceof HttpErrorResponse && erro.status === 304 && anterior) {
          return of(
            new HttpResponse({ status: 200, body: anterior.corpo, url: erro.url ?? req.url }),
          );
        }
        return throwError(() => erro);
      }),
    );
  };
}

function elegivel(req: HttpRequest<unknown>): boolean {
  return (
    req.method === 'GET' &&
    req.responseType === 'json' &&
    req.url.startsWith('/api/v1/') &&
    !req.url.startsWith('/api/v1/stream') &&
    !req.url.startsWith('/api/v1/auth')
  );
}

export const etagInterceptor: HttpInterceptorFn = criarEtagInterceptor();
