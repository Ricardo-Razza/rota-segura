import { Routes } from '@angular/router';
import { autenticadoGuard, permissaoGuard } from './core/auth/auth.guards';

export const routes: Routes = [
  {
    path: 'login',
    title: 'Entrar · Rota Segura',
    loadComponent: () => import('./features/login/login').then((m) => m.Login),
  },
  {
    // Vitrine dos componentes: não usa dados nem API, por isso fica fora da área autenticada.
    path: 'design-system',
    title: 'Design system · Rota Segura',
    loadComponent: () =>
      import('./features/design-system/design-system').then((m) => m.DesignSystem),
  },
  {
    // Modo TV: fora do shell (sem menu), mas autenticado.
    path: 'operacao',
    title: 'Modo operação · Rota Segura',
    canActivate: [autenticadoGuard, permissaoGuard('operacao.ver')],
    loadComponent: () => import('./features/operacao/operacao').then((m) => m.Operacao),
  },
  {
    path: '',
    canActivate: [autenticadoGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', loadChildren: () => import('./features/dashboard/dashboard.routes') },
      // Cada área exige a permissão do CORE que a libera (o menu, em DESTINOS e SECOES_*, usa as mesmas).
      {
        path: 'cadastros/escolas',
        title: 'Escolas e turmas · Rota Segura',
        canActivate: [permissaoGuard('escolas.editar')],
        loadComponent: () =>
          import('./features/cadastros/escolas-turmas').then((m) => m.EscolasTurmas),
      },
      {
        path: 'cadastros/calendario',
        title: 'Calendário escolar · Rota Segura',
        canActivate: [permissaoGuard('escolas.editar')],
        loadComponent: () => import('./features/cadastros/calendario').then((m) => m.Calendario),
      },
      {
        path: 'cadastros/alunos',
        title: 'Cadastro de alunos · Rota Segura',
        canActivate: [permissaoGuard('alunos.editar')],
        loadComponent: () =>
          import('./features/cadastros/alunos-cadastro').then((m) => m.AlunosCadastro),
      },
      {
        path: 'cadastros/leitores',
        title: 'Leitores faciais · Rota Segura',
        canActivate: [permissaoGuard('leitores.gerenciar')],
        loadComponent: () => import('./features/cadastros/leitores').then((m) => m.Leitores),
      },
      {
        path: 'cadastros/usuarios',
        title: 'Usuários · Rota Segura',
        canActivate: [permissaoGuard('usuarios.gerenciar')],
        loadComponent: () => import('./features/usuarios/usuarios').then((m) => m.Usuarios),
      },
      {
        path: 'escolas',
        canActivate: [permissaoGuard('escolas.ver')],
        loadChildren: () => import('./features/escolas/escolas.routes'),
      },
      {
        path: 'presenca',
        canActivate: [permissaoGuard('frequencia.ver')],
        loadChildren: () => import('./features/presenca/presenca.routes'),
      },
      {
        path: 'jornada',
        canActivate: [permissaoGuard('frequencia.ver')],
        loadChildren: () => import('./features/jornada/jornada.routes'),
      },
      {
        path: 'veiculos',
        canActivate: [permissaoGuard('transporte.ver')],
        loadChildren: () => import('./features/veiculos/veiculos.routes'),
      },
      {
        path: 'alertas',
        canActivate: [permissaoGuard('notificacoes.ver')],
        loadChildren: () => import('./features/alertas/alertas.routes'),
      },
      {
        path: 'alunos',
        canActivate: [permissaoGuard('alunos.ver')],
        loadChildren: () => import('./features/alunos/alunos.routes'),
      },
      {
        path: 'analises',
        canActivate: [permissaoGuard('frequencia.ver')],
        loadChildren: () => import('./features/analises/analises.routes'),
      },
      {
        path: 'relatorios',
        canActivate: [permissaoGuard('frequencia.ver')],
        loadChildren: () => import('./features/relatorios/relatorios.routes'),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
