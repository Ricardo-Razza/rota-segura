import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Veículos · LTG Escolar',
    loadComponent: () => import('./veiculos').then((m) => m.Veiculos),
  },
] satisfies Routes;
