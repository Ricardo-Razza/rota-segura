import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Alertas · LTG Escolar',
    loadComponent: () => import('./alertas').then((m) => m.Alertas),
  },
] satisfies Routes;
