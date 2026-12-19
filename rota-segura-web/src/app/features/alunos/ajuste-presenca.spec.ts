import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { JornadaDoDia, PresencaFechada } from '../../core/api/modelos';
import { AuthService } from '../../core/auth/auth.service';
import { AjustePresenca } from './ajuste-presenca';
import { horaDaLeitura } from './calendario.logica';

/** Dia fictício já fechado. */
function dia(presenca: Partial<PresencaFechada> = {}): JornadaDoDia {
  return {
    alunoId: 101,
    data: '2026-03-09',
    estado: 'AUSENTE',
    embarqueEm: null,
    veiculoId: null,
    chegadaEm: null,
    escolaId: 1,
    tempoTrajetoMin: null,
    divergencias: [],
    passos: [],
    leiturasIgnoradas: { duplicadas: 0, foraDeOrdem: 0 },
    semHorarios: true,
    presenca: {
      id: 55,
      situacao: 'ausente',
      minutosAtraso: null,
      primeiraLeitura: null,
      ajustada: false,
      ...presenca,
    },
  };
}

describe('ajuste manual da presença', () => {
  let fixture: ComponentFixture<AjustePresenca>;
  let http: HttpTestingController;
  let mudou: string[];

  async function montar(d: JornadaDoDia, permissoes = ['frequencia.ajustar']) {
    // O jsdom não abre <dialog>.
    HTMLDialogElement.prototype.showModal = function () {
      this.open = true;
    };
    HTMLDialogElement.prototype.close = function () {
      this.open = false;
      this.dispatchEvent(new Event('close'));
    };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { pode: (p: string) => permissoes.includes(p) } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AjustePresenca);
    fixture.componentRef.setInput('dia', d);
    mudou = [];
    fixture.componentInstance.mudou.subscribe((x) => mudou.push(x));
    await fixture.whenStable();
  }

  afterEach(() => {
    vi.restoreAllMocks();
    http.verify();
  });

  const el = () => fixture.nativeElement as HTMLElement;
  const botao = (nome: string) =>
    [...el().querySelectorAll('button')].find((b) => b.textContent!.trim() === nome)!;
  async function clicar(nome: string) {
    botao(nome).click();
    await fixture.whenStable();
  }
  async function digitar(seletor: string, valor: string) {
    const campo = el().querySelector<HTMLInputElement>(seletor)!;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }
  async function enviar() {
    el()
      .querySelector('form')!
      .dispatchEvent(new Event('submit', { cancelable: true }));
    await fixture.whenStable();
  }

  it('sem a permissão, mostra o dia mas não os botões', async () => {
    await montar(dia({ situacao: 'atraso', minutosAtraso: 12, primeiraLeitura: '07:42:00' }), []);
    expect(el().textContent).toContain('Atraso de 12 min');
    expect(el().textContent).toContain('Primeira leitura às 07:42');
    expect(botao('Ajustar presença')).toBeUndefined();
  });

  it('grava o atraso com minutos e observação e avisa quem mostra o dia', async () => {
    await montar(dia());
    await clicar('Ajustar presença');
    expect(botao('Ausente').getAttribute('aria-pressed')).toBe('true');
    await clicar('Atraso');
    await digitar('input[type=number]', '15');
    await digitar('textarea', '  Chegou com o responsável  ');
    await enviar();

    const pedido = http.expectOne((r) => r.url.endsWith('/core/frequencia/55'));
    expect(pedido.request.method).toBe('PATCH');
    expect(pedido.request.body).toEqual({
      situacao: 'atraso',
      observacao: 'Chegou com o responsável',
      minutos_atraso: 15,
    });
    pedido.flush({ data: {} });
    await fixture.whenStable();
    expect(mudou).toEqual(['2026-03-09']);
    expect(el().querySelector('form')).toBeNull();
  });

  it('observação curta ou atraso sem minutos não saem do painel', async () => {
    await montar(dia());
    await clicar('Ajustar presença');
    await clicar('Presente');
    await digitar('textarea', '  ok   ');
    await enviar();
    expect(el().querySelector('[role=alert]')!.textContent).toContain('pelo menos 5');

    await clicar('Atraso');
    await digitar('textarea', 'Observação fictícia');
    await enviar();
    expect(el().querySelector('[role=alert]')!.textContent).toContain('minutos de atraso');
  });

  it('recusa do servidor aparece no formulário, que continua preenchido', async () => {
    await montar(dia());
    await clicar('Ajustar presença');
    await clicar('Presente');
    await digitar('textarea', 'Observação fictícia');
    await enviar();
    http
      .expectOne((r) => r.url.endsWith('/core/frequencia/55'))
      .flush(
        { erro: { codigo: 'sem_permissao', mensagem: 'Sem permissão para ajustar.' } },
        { status: 403, statusText: 'Forbidden' },
      );
    await fixture.whenStable();
    expect(el().querySelector('[role=alert]')!.textContent).toContain(
      'Sem permissão para ajustar.',
    );
    expect(el().querySelector('textarea')!.value).toBe('Observação fictícia');
    expect(mudou).toEqual([]);
  });

  it('mostra quem ajustou e desfaz só depois de confirmar', async () => {
    await montar(dia({ situacao: 'presente', ajustada: true }));
    http
      .expectOne((r) => r.method === 'GET' && r.url.endsWith('/core/frequencia/55'))
      .flush({
        data: {
          observacao: 'Leitor estava desligado',
          ajustado_em: '2026-03-09T10:00:00',
          ajustado_por: { id: 1, nome: 'Gestora Fictícia' },
        },
      });
    await fixture.whenStable();
    expect(el().textContent).toContain('Ajustado manualmente');
    expect(el().textContent).toContain('Gestora Fictícia');
    expect(el().textContent).toContain('Leitor estava desligado');

    const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false);
    await clicar('Desfazer ajuste');
    http.expectNone((r) => r.url.endsWith('/desfazer'));

    confirmar.mockReturnValue(true);
    await clicar('Desfazer ajuste');
    http
      .expectOne((r) => r.url.endsWith('/core/frequencia/55/desfazer'))
      .flush({ data: [], aviso: null });
    await fixture.whenStable();
    http.match((r) => r.method === 'GET').forEach((p) => p.flush({ data: {} }));
    expect(mudou).toEqual(['2026-03-09']);
  });

  it('lê a hora da primeira leitura nos dois formatos', () => {
    expect(horaDaLeitura('07:42:10')).toBe('07:42');
    expect(horaDaLeitura('2026-03-09T07:42:10')).toBe('07:42');
    expect(horaDaLeitura(null)).toBeNull();
    expect(horaDaLeitura('texto')).toBeNull();
  });
});
