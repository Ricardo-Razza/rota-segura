import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Relatórios · LTG Escolar',
    loadComponent: () => import('./relatorios').then((m) => m.Relatorios),
  },
] satisfies Routes;
