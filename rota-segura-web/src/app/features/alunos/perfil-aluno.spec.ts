import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PerfilAluno } from './perfil-aluno';

const PERFIL = {
  aluno: {
    id: 101,
    nome: 'Ana Exemplo',
    iniciais: 'AE',
    turmaId: 1,
    turma: '3º A',
    anoEscolar: '3º ano',
    turno: 'Matutino',
    escolaId: 1,
    escolaNome: 'Escola Modelo Fictícia',
    veiculoId: 7,
    biometria: true,
  },
  jornadaHoje: null,
  responsaveis: [],
  situacaoResponsaveis: { pronto: true, completo: true },
  desatualizado: false,
};

describe('Perfil do aluno', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 10, 27, 12, 0));
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
  });

  afterEach(() => vi.useRealTimers());

  async function abrir(perfil: object = PERFIL) {
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PerfilAluno);
    fixture.componentRef.setInput('id', '101');
    fixture.detectChanges();
    await fixture.whenStable();
    http.expectOne((r) => r.url.endsWith('/alunos/101/perfil')).flush(perfil);
    const pedidos = http.match((r) => r.url.endsWith('/alunos/101/frequencia'));
    await fixture.whenStable();
    return { el: fixture.nativeElement as HTMLElement, pedidos, http, fixture };
  }

  it('mostra o aluno numa faixa com nome, dados em uma linha e o caminho de volta', async () => {
    const { el } = await abrir();
    const faixa = el.querySelector('.cabecalho')!;
    expect(faixa.querySelector('h1')!.textContent!.trim()).toBe('Ana Exemplo');
    expect(faixa.querySelector('p')!.textContent!.replace(/\s+/g, ' ').trim()).toBe(
      '3º A · 3º ano · Matutino · Escola Modelo Fictícia | Veículo #7 | Biometria cadastrada',
    );
    expect(faixa.querySelector('a[aria-label="Voltar para Alunos"]')).toBeTruthy();
  });

  it('troca a lista e o quadro de 90 dias pelo calendário, com indicadores compactos', async () => {
    const { el } = await abrir();
    expect(el.querySelector('rs-calendario-historico')).toBeTruthy();
    expect(el.textContent).not.toContain('Presença nos últimos 90 dias letivos');
    expect(el.querySelectorAll('rs-kpi-card.compacto').length).toBe(4);
    expect(el.querySelector('rs-chart-card.baixo')!.textContent).toContain('Responsáveis');
  });

  it('pede numa só chamada os dias corridos suficientes para 90 dias letivos', async () => {
    const { pedidos } = await abrir();
    expect(pedidos.length).toBe(1);
    // 140 dias corridos até 27/11/2026.
    expect(pedidos[0].request.params.get('inicio')).toBe('2026-07-11');
    expect(pedidos[0].request.params.get('fim')).toBe('2026-11-27');
  });

  it('atraso conta como presença; dia sem aula e dia ainda não fechado não viram falta', async () => {
    const { el, pedidos, fixture } = await abrir();
    pedidos[0].flush({
      dias: [
        { data: '2026-11-23', marca: 'PRESENCA', entradaEm: null, atrasoMin: null },
        { data: '2026-11-24', marca: 'ATRASO', entradaEm: null, atrasoMin: 12 },
        { data: '2026-11-25', marca: 'SEM_AULA', entradaEm: null, atrasoMin: null },
        { data: '2026-11-26', marca: 'FALTA', entradaEm: null, atrasoMin: null },
        { data: '2026-11-27', marca: 'PENDENTE', entradaEm: null, atrasoMin: null },
      ],
      desatualizado: false,
    });
    await fixture.whenStable();
    const texto = (rotulo: string) =>
      [...el.querySelectorAll('rs-kpi-card')].find((c) => c.textContent!.includes(rotulo))!
        .textContent!;
    // 2 presenças em 3 dias com aula fechados.
    expect(texto('Frequência')).toContain('66,7');
    expect(texto('Faltas')).toContain('1');
  });

  it('usa o mínimo da lei conforme o ano escolar e escreve o nível por extenso', async () => {
    const risco = async (anoEscolar: string) => {
      const { el, pedidos, fixture } = await abrir({
        ...PERFIL,
        aluno: { ...PERFIL.aluno, anoEscolar },
      });
      // 7 presenças em 10 dias, sem faltas seguidas: 70% de frequência.
      const dias = Array.from({ length: 10 }, (_, i) => ({
        data: `2026-11-${String(i + 10)}`,
        marca: [1, 4, 7].includes(i) ? 'FALTA' : 'PRESENCA',
        entradaEm: null,
        atrasoMin: null,
      }));
      pedidos[0].flush({ dias, desatualizado: false });
      await fixture.whenStable();
      const card = [...el.querySelectorAll('rs-kpi-card')].find((c) =>
        c.textContent!.includes('Risco'),
      )!;
      const texto = card.textContent!.replace(/\s+/g, ' ');
      fixture.destroy();
      return texto;
    };
    const fundamental = await risco('3º ano');
    expect(fundamental).toContain('Alto');
    expect(fundamental).toContain('frequência recente de 70% (mínimo: 75%)');
    const pre = await risco('Pré II');
    expect(pre).toContain('Médio');
    expect(pre).toContain('frequência recente de 70% (atenção abaixo de 88%)');
  });

  it('mostra a foto pelo link temporário', async () => {
    URL.createObjectURL = vi.fn(() => 'blob:foto-ficticia');
    URL.revokeObjectURL = vi.fn();
    const link = 'https://core.invalid/api/v1/alunos/101/foto?signature=ficticia';
    const { el, http, fixture } = await abrir({ ...PERFIL, fotoUrl: link });
    // Vai pelo repasse do BFF, sem sair do domínio do painel.
    http.expectOne((r) => r.url.includes('/core/alunos/101/foto?')).flush(new Blob(['x']));
    await fixture.whenStable();
    expect(el.querySelector('img.foto')!.getAttribute('src')).toBe('blob:foto-ficticia');
  });

  it('sem foto mostra as iniciais', async () => {
    const { el } = await abrir();
    expect(el.querySelector('img.foto')).toBeNull();
    expect(el.querySelector('span.foto')!.textContent!.trim()).toBe('AE');
  });
});
