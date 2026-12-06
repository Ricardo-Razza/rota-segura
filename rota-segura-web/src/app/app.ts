import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Toasts } from './core/toast/toasts';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Toasts],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(window:online)': 'online.set(true)',
    '(window:offline)': 'online.set(false)',
  },
  template: `
    @if (!online()) {
      <p class="offline" role="status">
        Sem conexão. Os dados voltam a atualizar quando a internet voltar.
      </p>
    }
    <router-outlet />
    <rs-toasts />
  `,
  styles: `
    .offline {
      position: fixed;
      inset: 0 0 auto;
      z-index: 2000;
      margin: 0;
      padding: 8px 16px;
      text-align: center;
      font-weight: 600;
      background: var(--superficie);
      color: var(--atencao-texto);
      border-bottom: 1px solid var(--atencao);
    }
  `,
})
export class App {
  protected readonly online = signal(navigator.onLine);
}
