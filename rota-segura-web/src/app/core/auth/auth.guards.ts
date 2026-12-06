import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from './auth.service';

/** Exige sessão. Ao recarregar a página, tenta restaurá-la pelo cookie de refresh antes de mandar ao login. */
export const autenticadoGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (auth.autenticado()) {
    return true;
  }
  return auth.renovar().pipe(map((ok) => (ok ? true : router.createUrlTree(['/login']))));
};

/** Só abre a rota (inclusive pela URL) com a permissão do CORE; sem ela, volta ao dashboard. */
export function permissaoGuard(permissao: string): CanActivateFn {
  return () =>
    inject(AuthService).pode(permissao) ? true : inject(Router).createUrlTree(['/dashboard']);
}
