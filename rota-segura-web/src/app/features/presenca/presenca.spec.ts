import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { PresencaHoje } from '../../core/api/modelos';
import { Grafico } from '../../shared/graficos/grafico';
import { Presenca } from './presenca';

/** O ECharts precisa de canvas; aqui basta a descrição. */
@Component({ selector: 'rs-grafico', template: '{{ descricao() }}' })
class GraficoFalso {
  readonly opcoes = input<unknown>();
  readonly descricao = input('');
}

type Fatia = { name: string; value: number; label: { show: boolean } };

const ALUNO = {
  id: 1,
  nome: 'Aluno Fictício',
  iniciais: 'AF',
  turma: 'A',
  escolaNome: 'Escola Fictícia',
};

function resposta(contagem: object, extra: object = {}): PresencaHoje {
  return {
    data: '2026-12-15',
    avaliadoEm: '2026-12-15T08:00:00',
    diaLetivo: true,
    contagem: { esperados: 40, naEscola: 30, embarcados: 5, frequencia: 75, ...contagem },
    semPresenca: { itens: [], pagina: 1, tamanho: 100, total: 0, totalPaginas: 0 },
    listaParcial: false,
    filtroParcial: false,
    desatualizado: false,
    incompleto: false,
    ...extra,
  } as unknown as PresencaHoje;
}

describe('Presença', () => {
  let fixtureAtual: ComponentFixture<Presenca>;

  async function abrir(hoje: PresencaHoje): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    TestBed.overrideComponent(Presenca, {
      remove: { imports: [Grafico] },
      add: { imports: [GraficoFalso] },
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Presenca);
    fixtureAtual = fixture;
    fixture.detectChanges();
    await fixture.whenStable();
    http.expectOne((r) => r.url === '/api/v1/presenca/hoje').flush(hoje);
    http
      .expectOne((r) => r.url === '/api/v1/presenca/periodo')
      .flush({ inicio: '2026-12-15', fim: '2026-12-15', dias: [], frequenciaMedia: null });
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('sem as leituras mostra "ainda não disponível", nunca zero, e explica a lista', async () => {
    const tela = await abrir(
      resposta({ aguardando: 10, ausentes: null, divergentes: null }, { listaParcial: true }),
    );
    const texto = tela.textContent ?? '';
    expect(texto).toContain('ainda não disponível');
    expect(texto).toContain('quando a escola fechar o dia');
    expect(texto).toContain('10 alunos ainda não chegaram');
    expect(texto).not.toContain('Todos os esperados já chegaram');
    expect(tela.querySelector('a[href^="/alertas"]')).toBeNull();
  });

  it('com o dia fechado lista os ausentes, sem atalho para a jornada que ainda não existe', async () => {
    const tela = await abrir(
      resposta(
        { aguardando: 0, ausentes: 1, divergentes: null },
        {
          semPresenca: {
            itens: [{ aluno: ALUNO, jornada: { estado: 'AUSENTE', embarqueEm: null } }],
            total: 1,
          },
        },
      ),
    );
    expect(tela.textContent).toContain('Aluno Fictício');
    expect(tela.textContent).not.toContain('Ver jornada');
  });

  it('o gráfico não escreve os zeros em volta: eles ficam só na legenda', async () => {
    await abrir(resposta({ aguardando: 5, ausentes: 0, divergentes: 0 }));
    const graficos = fixtureAtual.debugElement.queryAll(By.directive(GraficoFalso));
    const opcoes = graficos[0].componentInstance.opcoes() as { series: { data: Fatia[] }[] };
    const comRotulo = opcoes.series[0].data.filter((f) => f.label.show).map((f) => f.value);
    expect(comRotulo).toEqual([30, 5, 5]);
  });

  it('com as leituras mantém divergentes e o atalho para a jornada', async () => {
    const tela = await abrir(
      resposta(
        { aguardando: 4, ausentes: 1, divergentes: 0 },
        {
          semPresenca: {
            itens: [{ aluno: ALUNO, jornada: { estado: 'AUSENTE', embarqueEm: null } }],
            total: 1,
          },
        },
      ),
    );
    expect(tela.textContent).toContain('Ver jornada');
    expect(tela.textContent).toContain('Embarcados');
    expect(tela.textContent).not.toContain('ainda não disponível');
  });
});
