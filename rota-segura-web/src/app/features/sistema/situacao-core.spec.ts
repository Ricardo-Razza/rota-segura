import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SituacaoDoCore } from '../../core/api/modelos';
import { SituacaoCore } from './situacao-core';

const URL = '/api/v1/sistema/core';

function situacao(extra: Partial<SituacaoDoCore> = {}): SituacaoDoCore {
  return {
    sistema: 'Rota Segura CORE',
    versao: '2026.12.04-ficticio',
    ambiente: 'homologacao',
    dataHora: '2026-12-05T10:00:00-03:00',
    obtidoEm: '2026-12-05T13:00:00Z',
    desatualizado: false,
    ...extra,
  };
}

describe('card de conexão com o CORE', () => {
  let fixture: ComponentFixture<SituacaoCore>;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(SituacaoCore);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  const texto = () => (fixture.nativeElement as HTMLElement).textContent ?? '';
  const el = () => fixture.nativeElement as HTMLElement;

  async function responder(corpo: SituacaoDoCore) {
    http.expectOne(URL).flush(corpo);
    await fixture.whenStable();
  }

  it('mostra o carregando enquanto o CORE não responde', () => {
    expect(el().querySelector('[aria-busy="true"]')).not.toBeNull();
    http.expectOne(URL);
  });

  it('mostra sistema, ambiente e versão do CORE', async () => {
    await responder(situacao());

    // O nome técnico do servidor não aparece para o usuário.
    expect(texto()).not.toContain('CORE');
    expect(texto()).toContain('homologacao');
    expect(texto()).toContain('2026.12.04-ficticio');
    expect(texto()).not.toContain('Dados desatualizados');
  });

  it('avisa quando é o último valor bom (CORE sem responder agora)', async () => {
    await responder(situacao({ desatualizado: true }));

    expect(texto()).toContain('Dados desatualizados');
    expect(texto()).toContain('2026.12.04-ficticio');
  });

  it('fica vazio quando o CORE responde sem a situação', async () => {
    await responder(situacao({ sistema: null }));

    expect(texto()).toContain('O servidor da rede respondeu sem informar a situação.');
  });

  it('com o CORE fora do ar mostra o erro e tenta de novo', async () => {
    http
      .expectOne(URL)
      .flush(
        { erro: { codigo: 'fonte_indisponivel', mensagem: 'Fonte de dados indisponível.' } },
        { status: 503, statusText: 'Service Unavailable' },
      );
    await fixture.whenStable();

    expect(el().querySelector('[role="alert"]')?.textContent).toContain(
      'O servidor da rede não respondeu',
    );
    el().querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    await fixture.whenStable();

    await responder(situacao());
    expect(texto()).toContain('2026.12.04-ficticio');
  });
});
