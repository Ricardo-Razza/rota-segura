import { DOCUMENT, inject, Injectable } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { SwUpdate } from '@angular/service-worker';
import { filter, take } from 'rxjs';

/** Abas que ficam abertas o dia todo (modo TV) também precisam descobrir a versão nova. */
const INTERVALO_MS = 10 * 60_000;

/**
 * Troca a versão do painel assim que a nova termina de baixar. Sem isso, o cache do PWA abre a tela
 * antiga depois de um deploy, e ela pode quebrar com as respostas da API nova.
 */
@Injectable({ providedIn: 'root' })
export class AtualizacaoService {
  private readonly sw = inject(SwUpdate);
  private readonly router = inject(Router);
  private readonly documento = inject(DOCUMENT);

  iniciar(): void {
    if (!this.sw.isEnabled) {
      return;
    }
    this.sw.versionUpdates
      .pipe(
        filter((e) => e.type === 'VERSION_READY'),
        take(1),
      )
      .subscribe(() => this.atualizar());
    // O navegador descartou arquivos da versão em uso: só recarregando a página volta a funcionar.
    this.sw.unrecoverable.pipe(take(1)).subscribe(() => this.recarregar());
    setInterval(() => void this.sw.checkForUpdate().catch(() => undefined), INTERVALO_MS);
  }

  /** Quem está preenchendo algo não perde o que digitou: a troca espera a próxima tela. */
  private atualizar(): void {
    if (!this.preenchendo()) {
      this.recarregar();
      return;
    }
    this.router.events
      .pipe(
        filter((e) => e instanceof NavigationEnd),
        take(1),
      )
      .subscribe(() => this.recarregar());
  }

  private preenchendo(): boolean {
    return (
      this.documento.querySelector('[role="dialog"], dialog[open]') !== null ||
      !!this.documento.activeElement?.matches('input, select, textarea')
    );
  }

  /** Separado para o teste: o jsdom não recarrega a página. */
  recarregar(): void {
    this.documento.location.reload();
  }
}
