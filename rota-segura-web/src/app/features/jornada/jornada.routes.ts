import { Routes } from '@angular/router';

export default [
  {
    path: '',
    title: 'Jornada do aluno · LTG Escolar',
    loadComponent: () => import('./jornada').then((m) => m.Jornada),
  },
] satisfies Routes;
