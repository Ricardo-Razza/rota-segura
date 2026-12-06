import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';

describe('App', () => {
  it('monta a aplicação com a área de avisos', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('rs-toasts')).not.toBeNull();
  });

  it('avisa quando a conexão cai e some quando volta', async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([])],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const aviso = () => fixture.nativeElement.querySelector('.offline');

    window.dispatchEvent(new Event('offline'));
    await fixture.whenStable();
    expect(aviso()?.textContent).toContain('Sem conexão');

    window.dispatchEvent(new Event('online'));
    await fixture.whenStable();
    expect(aviso()).toBeNull();
  });

  it('carrega cada feature sob demanda e protege a área autenticada', () => {
    const area = routes.find((rota) => rota.path === '');

    expect(area?.canActivate?.length).toBe(1);
    const features = (area?.children ?? []).filter((rota) => rota.path);
    expect(features.map((rota) => rota.path)).toEqual([
      'dashboard',
      'cadastros/escolas',
      'cadastros/calendario',
      'cadastros/alunos',
      'cadastros/leitores',
      'cadastros/usuarios',
      'escolas',
      'presenca',
      'jornada',
      'veiculos',
      'alertas',
      'alunos',
      'analises',
      'relatorios',
    ]);
    expect(
      features.every((rota) => typeof (rota.loadChildren ?? rota.loadComponent) === 'function'),
    ).toBe(true);
    // Toda área, menos o dashboard, exige a permissão do CORE que a libera.
    expect(
      features
        .filter((rota) => rota.path !== 'dashboard')
        .every((rota) => rota.canActivate?.length === 1),
    ).toBe(true);
  });
});
