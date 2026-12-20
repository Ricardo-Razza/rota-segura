import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Dashboard · LTG Escolar',
    loadComponent: () => import('./dashboard').then((m) => m.Dashboard),
  },
] satisfies Routes;
