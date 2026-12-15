import { TestBed } from '@angular/core/testing';
import { NavigationEnd, Router } from '@angular/router';
import { SwUpdate } from '@angular/service-worker';
import { Subject } from 'rxjs';
import { AtualizacaoService } from './atualizacao.service';

describe('AtualizacaoService', () => {
  const versoes = new Subject<{ type: string }>();
  const irrecuperavel = new Subject<unknown>();
  const navegacao = new Subject<unknown>();
  const checkForUpdate = vi.fn().mockRejectedValue(new Error('sem rede'));
  let recarregar: ReturnType<typeof vi.spyOn>;

  function iniciar(isEnabled = true): void {
    TestBed.configureTestingModule({
      providers: [
        { provide: Router, useValue: { events: navegacao } },
        {
          provide: SwUpdate,
          useValue: {
            isEnabled,
            versionUpdates: versoes,
            unrecoverable: irrecuperavel,
            checkForUpdate,
          },
        },
      ],
    });
    const servico = TestBed.inject(AtualizacaoService);
    recarregar = vi.spyOn(servico, 'recarregar').mockImplementation(() => undefined);
    servico.iniciar();
  }

  beforeEach(() => {
    vi.useFakeTimers();
    checkForUpdate.mockClear();
  });

  afterEach(() => {
    vi.useRealTimers();
    document.body.replaceChildren();
  });

  it('recarrega uma vez quando a versão nova está pronta, não quando só foi detectada', () => {
    iniciar();
    versoes.next({ type: 'VERSION_DETECTED' });
    expect(recarregar).not.toHaveBeenCalled();
    versoes.next({ type: 'VERSION_READY' });
    versoes.next({ type: 'VERSION_READY' });
    expect(recarregar).toHaveBeenCalledTimes(1);
  });

  it('com um campo em uso espera a próxima tela', () => {
    iniciar();
    const campo = document.body.appendChild(document.createElement('input'));
    campo.focus();
    versoes.next({ type: 'VERSION_READY' });
    expect(recarregar).not.toHaveBeenCalled();
    navegacao.next(new NavigationEnd(1, '/alunos', '/alunos'));
    expect(recarregar).toHaveBeenCalledTimes(1);
  });

  it('com uma gaveta aberta espera a próxima tela', () => {
    iniciar();
    document.body.appendChild(document.createElement('div')).setAttribute('role', 'dialog');
    versoes.next({ type: 'VERSION_READY' });
    expect(recarregar).not.toHaveBeenCalled();
  });

  it('recarrega quando o cache fica irrecuperável', () => {
    iniciar();
    irrecuperavel.next({});
    expect(recarregar).toHaveBeenCalledTimes(1);
  });

  it('procura versão nova de tempos em tempos e ignora falha de rede', () => {
    iniciar();
    vi.advanceTimersByTime(20 * 60_000);
    expect(checkForUpdate).toHaveBeenCalledTimes(2);
  });

  it('sem service worker não faz nada', () => {
    iniciar(false);
    versoes.next({ type: 'VERSION_READY' });
    vi.advanceTimersByTime(20 * 60_000);
    expect(recarregar).not.toHaveBeenCalled();
    expect(checkForUpdate).not.toHaveBeenCalled();
  });
});
