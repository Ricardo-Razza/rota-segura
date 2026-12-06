import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { PerfilCore, UsuarioCore, Usuarios, pendencia } from './usuarios';

const PERFIS: PerfilCore[] = [
  { codigo: 'secretaria', nome: 'Secretaria', escopo: 'rede', permissoes: ['alunos.ver'] },
  {
    codigo: 'gestor_escolar',
    nome: 'Gestor escolar',
    escopo: 'escola',
    permissoes: ['frequencia.ver'],
  },
];

const USUARIO: UsuarioCore = {
  id: 7,
  nome: 'Pessoa Fictícia',
  email: 'pessoa@escola.invalid',
  ativo: true,
  senha_definida: false,
  ultimo_acesso_em: null,
  perfis: [
    {
      codigo: 'gestor_escolar',
      nome: 'Gestor escolar',
      escola: { id: 3, nome: 'Escola Fictícia' },
    },
  ],
};

describe('pendência do formulário de usuário', () => {
  const base = { id: null, nome: 'Pessoa Fictícia', email: 'pessoa@escola.invalid' };

  it('exige nome, e-mail válido, perfil e a escola do perfil escolar', () => {
    expect(
      pendencia(
        { ...base, nome: 'Jo', perfis: [{ perfil: 'secretaria', escola_id: null }] },
        PERFIS,
      ),
    ).toContain('nome');
    expect(
      pendencia(
        { ...base, email: 'sem-arroba', perfis: [{ perfil: 'secretaria', escola_id: null }] },
        PERFIS,
      ),
    ).toContain('e-mail');
    expect(pendencia({ ...base, perfis: [{ perfil: '', escola_id: null }] }, PERFIS)).toContain(
      'perfil',
    );
    expect(
      pendencia({ ...base, perfis: [{ perfil: 'gestor_escolar', escola_id: null }] }, PERFIS),
    ).toContain('escola');
    expect(
      pendencia({ ...base, perfis: [{ perfil: 'gestor_escolar', escola_id: 3 }] }, PERFIS),
    ).toBeNull();
    expect(
      pendencia({ ...base, perfis: [{ perfil: 'secretaria', escola_id: null }] }, PERFIS),
    ).toBeNull();
  });
});

describe('tela de usuários', () => {
  let fixture: ComponentFixture<Usuarios>;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Usuarios);
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/usuarios' && r.params.get('page') === '1')
      .flush({ data: [USUARIO], meta: { page: 1, per_page: 15, total: 1 } });
    http.expectOne('/api/v1/core/perfis').flush({ data: PERFIS });
    http
      .expectOne((r) => r.url === '/api/v1/core/escolas')
      .flush({ data: [{ id: 3, nome: 'Escola Fictícia' }] });
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  const el = () => fixture.nativeElement as HTMLElement;

  it('lista os usuários com perfil, escola e situação, e os perfis com as permissões', () => {
    const texto = el().textContent ?? '';
    expect(texto).toContain('Pessoa Fictícia');
    expect(texto).toContain('Gestor escolar (Escola Fictícia)');
    expect(texto).toContain('aguardando senha');
    expect(texto).toContain('frequencia.ver');
  });

  it('busca pelo termo e volta para a primeira página', async () => {
    const campo = el().querySelector<HTMLInputElement>('input[type="search"]')!;
    campo.value = 'pessoa';
    campo.form!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    http
      .expectOne((r) => r.url === '/api/v1/core/usuarios' && r.params.get('busca') === 'pessoa')
      .flush({ data: [], meta: { page: 1, per_page: 15, total: 0 } });
    await fixture.whenStable();
    expect(el().textContent).toContain('Nenhum usuário encontrado.');
  });

  it('desativar pede confirmação e chama o CORE', async () => {
    const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(true);
    const botao = [...el().querySelectorAll('button')].find((b) =>
      b.textContent?.includes('Desativar'),
    )!;
    botao.click();

    http
      .expectOne({ method: 'POST', url: '/api/v1/core/usuarios/7/desativar' })
      .flush({ data: { ...USUARIO, ativo: false } });
    await fixture.whenStable();
    http
      .expectOne((r) => r.url === '/api/v1/core/usuarios')
      .flush({ data: [], meta: { page: 1, per_page: 15, total: 0 } });
    expect(confirmar).toHaveBeenCalled();
    confirmar.mockRestore();
  });
});
