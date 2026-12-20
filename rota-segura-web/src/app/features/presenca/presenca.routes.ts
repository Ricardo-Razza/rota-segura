import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Presença do dia · LTG Escolar',
    loadComponent: () => import('./presenca').then((m) => m.Presenca),
  },
] satisfies Routes;
