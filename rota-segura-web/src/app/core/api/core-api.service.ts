import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { API } from '../auth/auth.models';
import { SEM_TOAST_DE_ERRO } from '../auth/erro.interceptor';

/** Lista do CORE: `{data, meta}` (algumas, como leitores, vêm sem `meta`). */
export interface ListaCore<T> {
  data: T[];
  meta?: { page: number; per_page: number; total: number };
}

/** Leitura mostra o próprio erro no card (sem toast); escrita mostra o toast com a mensagem do CORE. */
const LEITURA = { context: new HttpContext().set(SEM_TOAST_DE_ERRO, true) };

/**
 * Telas de cadastro: falam com o CORE pelo repasse do BFF (`/api/v1/core/...`), no formato do CORE
 * (snake_case). O CORE confere a permissão de cada chamada; o front só esconde o que o usuário não pode.
 */
@Injectable({ providedIn: 'root' })
export class CoreApi {
  private readonly http = inject(HttpClient);

  listar<T>(
    recurso: string,
    params: Record<string, string | number> = {},
  ): Observable<ListaCore<T>> {
    return this.http.get<ListaCore<T>>(`${API}/core/${recurso}`, { ...LEITURA, params });
  }

  obter<T>(recurso: string): Observable<T> {
    return this.http.get<{ data: T }>(`${API}/core/${recurso}`, LEITURA).pipe(map((r) => r.data));
  }

  criar<T>(recurso: string, corpo: unknown): Observable<T> {
    return this.http.post<{ data: T }>(`${API}/core/${recurso}`, corpo).pipe(map((r) => r.data));
  }

  alterar<T>(recurso: string, corpo: unknown): Observable<T> {
    return this.http.patch<{ data: T }>(`${API}/core/${recurso}`, corpo).pipe(map((r) => r.data));
  }

  /** Ação sem formulário (desativar, reativar, encerrar, enviar...). */
  acao<T>(recurso: string, corpo: unknown = {}): Observable<T> {
    return this.http.post<{ data: T }>(`${API}/core/${recurso}`, corpo).pipe(map((r) => r?.data));
  }

  remover(recurso: string): Observable<void> {
    return this.http.delete<void>(`${API}/core/${recurso}`);
  }
}
