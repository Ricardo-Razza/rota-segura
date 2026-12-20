import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Análises · LTG Escolar',
    loadComponent: () => import('./analises').then((m) => m.Analises),
  },
] satisfies Routes;
