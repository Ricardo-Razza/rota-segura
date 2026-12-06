import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../../core/auth/auth.service';
import { Leitores } from './leitores';

const LEITOR = {
  id: 4,
  descricao: 'Ônibus Fictício 07',
  tipo: 'veicular',
  escola: { id: 3, nome: 'Escola Fictícia' },
  veiculo_id: null,
  id_isup: 'X1',
  mac: null,
  alunos: { vinculados: 10, enviados: 8, pendentes: 2, com_falha: 1 },
};

describe('Leitores', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { pode: () => true, usuario: () => null } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('mostra contagens, pendências e testa, vincula e envia o leitor escolhido', async () => {
    const fixture = TestBed.createComponent(Leitores);
    await fixture.whenStable();
    for (const r of http.match((r) => r.url === '/api/v1/core/leitores')) {
      r.flush({ data: [LEITOR] });
    }
    http.expectOne((r) => r.url === '/api/v1/core/escolas').flush({ data: [] });
    http.expectOne((r) => r.url === '/api/v1/core/veiculos').flush({ data: [] });
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('No ônibus (embarque)');

    const select = el.querySelector<HTMLSelectElement>('.rs-pagina__acoes select')!;
    select.value = '4';
    select.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/leitores/4/pendencias')
      .flush({
        data: [
          {
            vinculo_id: 1,
            aluno: { id: 9, nome: 'Aluno Fictício', tem_foto: false },
            tentativas: 3,
            ultimo_erro: 'sem foto',
            ultima_tentativa_em: null,
          },
        ],
        meta: { page: 1, per_page: 100, total: 1 },
      });
    await fixture.whenStable();
    expect(el.textContent).toContain('Aluno Fictício');
    expect(el.textContent).toContain('Sem foto (não dá para enviar)');

    const botao = (t: string) =>
      [...el.querySelectorAll('button')].find((b) => b.textContent?.trim() === t)!;
    const recarregar = async () => {
      await fixture.whenStable();
      http
        .expectOne((r) => r.url === '/api/v1/core/leitores/4/pendencias')
        .flush({ data: [], meta: { page: 1, per_page: 100, total: 0 } });
      for (const r of http.match((r) => r.url === '/api/v1/core/leitores')) {
        r.flush({ data: [LEITOR] });
      }
    };

    botao('Testar conexão').click();
    http
      .expectOne({ method: 'GET', url: '/api/v1/core/leitores/4/testar' })
      .flush({ data: { ok: true, etapas: ['core', 'gateway', 'leitor'] } });
    await recarregar();
    await fixture.whenStable();
    expect(el.textContent).toContain('Conexão ok: core → gateway → leitor');

    botao('Vincular alunos ativos').click();
    http
      .expectOne({ method: 'POST', url: '/api/v1/core/leitores/4/vincular-alunos' })
      .flush({ data: { criados: 2, ja_vinculados: 8 } });
    await recarregar();
    await fixture.whenStable();

    botao('Enviar pendentes').click();
    http
      .expectOne({ method: 'POST', url: '/api/v1/core/leitores/4/enviar' })
      .flush(null, { status: 202, statusText: 'Accepted' });
    await recarregar();
  });
});
