import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../../core/auth/auth.service';
import { Cadastro, CampoCadastro, corpoDoFormulario } from '../../shared/ui/cadastro';
import { AlunoCadastro, AlunosCadastro, rotuloTurma } from './alunos-cadastro';
import { mesDe } from './calendario';

const comPermissoes = (permissoes: string[]) => ({
  provide: AuthService,
  useValue: { pode: (p: string) => permissoes.includes(p), usuario: () => null },
});

// jsdom não implementa <dialog>: o suficiente para abrir e fechar (como em painel-filtros.spec).
beforeAll(() => {
  HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
    this.setAttribute('open', '');
  };
  HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) {
    this.removeAttribute('open');
    this.dispatchEvent(new Event('close'));
  };
});

describe('regras dos cadastros', () => {
  it('corpo do formulário: vazio vira null, número vira número e campo sem nulo some', () => {
    const campos: CampoCadastro[] = [
      { chave: 'nome', rotulo: 'Nome', tipo: 'texto' },
      { chave: 'codigo_inep', rotulo: 'INEP', tipo: 'texto' },
      { chave: 'latitude', rotulo: 'Lat', tipo: 'numero' },
      { chave: 'turno_id', rotulo: 'Turno', tipo: 'selecao', opcoes: [{ valor: 1, rotulo: 'M' }] },
      {
        chave: 'situacao',
        rotulo: 'Sit',
        tipo: 'selecao',
        opcoes: [{ valor: 'iniciada', rotulo: 'I' }],
        semNulo: true,
      },
    ];
    expect(
      corpoDoFormulario(campos, {
        nome: ' Escola Fictícia ',
        codigo_inep: '',
        latitude: '-29.9',
        turno_id: '1',
        situacao: '',
      }),
    ).toEqual({ nome: 'Escola Fictícia', codigo_inep: null, latitude: -29.9, turno_id: 1 });
  });

  it('mês do calendário vai do dia 1 ao último dia (fevereiro bissexto incluso)', () => {
    expect(mesDe('2028-02-15')).toEqual({ inicio: '2028-02-01', fim: '2028-02-29' });
    expect(mesDe('2026-12-05')).toEqual({ inicio: '2026-12-01', fim: '2026-12-31' });
  });

  it('rótulo da turma junta série, turma, turno e escola', () => {
    expect(
      rotuloTurma({
        id: 1,
        serie: '5º ANO',
        descricao: '51',
        turno: { id: 1, nome: 'matutino' },
        ano_letivo: 2026,
        escola: { id: 3, nome: 'Escola Fictícia' },
      }),
    ).toBe('5º ANO 51 · matutino · Escola Fictícia');
    expect(rotuloTurma(null)).toBe('—');
  });
});

describe('cadastro genérico', () => {
  let http: HttpTestingController;

  function montar(permissoes: string[]) {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), comPermissoes(permissoes)],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Cadastro);
    fixture.componentRef.setInput('titulo', 'Escolas');
    fixture.componentRef.setInput('rotuloNovo', 'Nova escola');
    fixture.componentRef.setInput('recurso', 'escolas');
    fixture.componentRef.setInput('recursoDe', (id: number) => `escolas/${id}`);
    fixture.componentRef.setInput('colunas', [
      { titulo: 'Nome', valor: (r: Record<string, unknown>) => r['nome'] },
    ]);
    fixture.componentRef.setInput('campos', [
      { chave: 'nome', rotulo: 'Nome', tipo: 'texto', obrigatorio: true },
    ]);
    fixture.componentRef.setInput('permissaoEdicao', 'escolas.editar');
    return fixture;
  }

  afterEach(() => http.verify());

  it('sem a permissão de edição mostra a lista sem botões de criar e editar', async () => {
    const fixture = montar(['escolas.ver']);
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/escolas')
      .flush({ data: [{ id: 1, nome: 'Escola Fictícia' }] });
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Escola Fictícia');
    expect(el.textContent).not.toContain('Nova escola');
    expect(el.textContent).not.toContain('Editar');
  });

  it('edita e manda só os campos do formulário ao CORE', async () => {
    const fixture = montar(['escolas.editar']);
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/escolas')
      .flush({ data: [{ id: 1, nome: 'Escola Fictícia' }] });
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    [...el.querySelectorAll('button')].find((b) => b.textContent?.trim() === 'Editar')!.click();
    await fixture.whenStable();
    const campo = el.querySelector<HTMLInputElement>('dialog input')!;
    campo.value = 'Escola Fictícia Nova';
    campo.dispatchEvent(new Event('input'));
    el.querySelector('dialog form')!.dispatchEvent(new Event('submit'));

    const req = http.expectOne({ method: 'PATCH', url: '/api/v1/core/escolas/1' });
    expect(req.request.body).toEqual({ nome: 'Escola Fictícia Nova' });
    req.flush({ data: { id: 1, nome: 'Escola Fictícia Nova' } });
    await fixture.whenStable();
    http.expectOne((r) => r.url === '/api/v1/core/escolas').flush({ data: [] });
  });
});

describe('cadastro de alunos', () => {
  let http: HttpTestingController;

  const ALUNO: AlunoCadastro = {
    id: 9,
    nome: 'Aluno Fictício',
    situacao: 'ativo',
    identificador: 'A-9',
    tem_foto: false,
    foto_url: null,
    matricula_vigente: null,
    matriculas: [],
    responsaveis: [],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        comPermissoes(['alunos.editar']),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('abre a ficha logo abaixo da linha do aluno e recolhe ao tocar de novo', async () => {
    const fixture = TestBed.createComponent(AlunosCadastro);
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/alunos' && r.params.get('situacao') === 'ativo')
      .flush({ data: [ALUNO], meta: { page: 1, per_page: 15, total: 1 } });
    http
      .expectOne((r) => r.url === '/api/v1/core/escolas')
      .flush({ data: [{ id: 3, nome: 'Escola Fictícia' }] });
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const abrir = () =>
      [...el.querySelectorAll('tbody button')].find((b) =>
        /Abrir|Fechar/.test(b.textContent ?? ''),
      ) as HTMLButtonElement;

    expect(abrir().getAttribute('aria-expanded')).toBe('false');
    abrir().click();
    await fixture.whenStable();
    http.expectOne('/api/v1/core/alunos/9').flush({ data: ALUNO });
    await fixture.whenStable();

    const linhas = [...el.querySelectorAll('tbody > tr')];
    expect(linhas).toHaveLength(2);
    expect(linhas[1].classList).toContain('ficha');
    expect(linhas[1].querySelector('#ficha-aluno-9')?.textContent).toContain('Matrículas');
    expect(abrir().textContent?.trim()).toBe('Fechar');
    expect(abrir().getAttribute('aria-expanded')).toBe('true');

    abrir().click();
    await fixture.whenStable();
    expect(el.querySelectorAll('tbody > tr')).toHaveLength(1);
    expect(abrir().textContent?.trim()).toBe('Abrir');
  });

  it('abre o aluno, matricula numa turma e envia a foto', async () => {
    const fixture = TestBed.createComponent(AlunosCadastro);
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/alunos' && r.params.get('situacao') === 'ativo')
      .flush({ data: [ALUNO], meta: { page: 1, per_page: 15, total: 1 } });
    http
      .expectOne((r) => r.url === '/api/v1/core/escolas')
      .flush({ data: [{ id: 3, nome: 'Escola Fictícia' }] });
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    const botao = (texto: string) =>
      [...el.querySelectorAll('button')].find((b) => b.textContent?.trim().startsWith(texto))!;

    botao('Abrir').click();
    await fixture.whenStable();
    http.expectOne('/api/v1/core/alunos/9').flush({ data: ALUNO });
    await fixture.whenStable();
    expect(el.textContent).toContain('Sem matrícula.');

    botao('Matricular').click();
    await fixture.whenStable();
    const [escola, turma] = [...el.querySelectorAll<HTMLSelectElement>('dialog select')];
    escola.value = '3';
    escola.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    http.expectOne('/api/v1/core/escolas/3/turmas').flush({
      data: [
        {
          id: 21,
          serie: '5º ANO',
          descricao: '51',
          turno: { id: 1, nome: 'matutino' },
          ano_letivo: 2026,
        },
      ],
    });
    await fixture.whenStable();
    turma.value = '21';
    turma.dispatchEvent(new Event('change'));
    el.querySelector('dialog form')!.dispatchEvent(new Event('submit'));

    const req = http.expectOne({ method: 'POST', url: '/api/v1/core/alunos/9/matriculas' });
    expect(req.request.body).toEqual(
      expect.objectContaining({ turma_id: 21, encerrar_anterior: true }),
    );
    req.flush({ data: { id: 50 } });
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/alunos')
      .flush({ data: [ALUNO], meta: { page: 1, per_page: 15, total: 1 } });
    http.expectOne('/api/v1/core/alunos/9').flush({ data: ALUNO });
    await fixture.whenStable();

    const arquivo = new File(['x'], 'foto.jpg', { type: 'image/jpeg' });
    const entrada = el.querySelector<HTMLInputElement>('input[type="file"]')!;
    Object.defineProperty(entrada, 'files', { value: [arquivo] });
    entrada.dispatchEvent(new Event('change'));
    const foto = http.expectOne({ method: 'POST', url: '/api/v1/core/alunos/9/foto' });
    expect((foto.request.body as FormData).get('foto')).toBe(arquivo);
    foto.flush({ data: ALUNO });
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/alunos')
      .flush({ data: [ALUNO], meta: { page: 1, per_page: 15, total: 1 } });
    http.expectOne('/api/v1/core/alunos/9').flush({ data: ALUNO });
  });
});
