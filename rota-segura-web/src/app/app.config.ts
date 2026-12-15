import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import localePt from '@angular/common/locales/pt';
import {
  ApplicationConfig,
  inject,
  isDevMode,
  LOCALE_ID,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { provideServiceWorker } from '@angular/service-worker';
import { provideEchartsCore } from 'ngx-echarts';
import { routes } from './app.routes';
import { AtualizacaoService } from './core/atualizacao/atualizacao.service';
import { authInterceptor } from './core/auth/auth.interceptor';
import { erroInterceptor } from './core/auth/erro.interceptor';
import { etagInterceptor } from './core/api/etag.interceptor';

registerLocaleData(localePt);

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()),
    // O de erro fica por fora: só vê a falha depois que o de autenticação tentou renovar a sessão.
    // O de ETag fica por dentro: transforma o 304 em resposta antes de qualquer outro ver como erro.
    provideHttpClient(withInterceptors([erroInterceptor, authInterceptor, etagInterceptor])),
    { provide: LOCALE_ID, useValue: 'pt-BR' },
    // ECharts sob demanda e só com os módulos usados: não pesa no login nem nas telas sem gráfico.
    provideEchartsCore({
      echarts: () => import('./shared/graficos/echarts-enxuto').then((m) => m.default),
    }),
    // Só o shell estático vai para o cache (ngsw-config.json); /api nunca: dados de menores e sessão.
    provideServiceWorker('ngsw-worker.js', {
      enabled: !isDevMode(),
      registrationStrategy: 'registerWhenStable:30000',
    }),
    provideAppInitializer(() => inject(AtualizacaoService).iniciar()),
  ],
};
