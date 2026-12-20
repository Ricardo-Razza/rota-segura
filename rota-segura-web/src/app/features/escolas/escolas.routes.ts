import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Escolas · LTG Escolar',
    loadComponent: () => import('./escolas').then((m) => m.Escolas),
  },
] satisfies Routes;
