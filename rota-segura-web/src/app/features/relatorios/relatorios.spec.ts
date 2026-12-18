import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { periodoDoPreset } from '../../shared/ui/date-range-picker';
import { Relatorios } from './relatorios';

describe('Relatórios', () => {
  it('já abre com "7 dias" e pede a prévia sem esperar o usuário escolher datas', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Relatorios);
    fixture.detectChanges();
    await fixture.whenStable();

    const esperado = periodoDoPreset('7dias');
    const previa = http.expectOne('/api/v1/relatorios/previa');
    expect(previa.request.method).toBe('POST');
    expect(previa.request.body).toMatchObject({
      tipo: 'FREQUENCIA',
      dataInicio: esperado.inicio,
      dataFim: esperado.fim,
    });
    previa.flush({
      tabela: { titulo: 'Frequência por aluno', periodo: 'x', colunas: ['ID'], linhas: [['1']] },
      totalLinhas: 1,
    });
    http.expectOne('/api/v1/relatorios/agendados').flush([]);
    fixture.detectChanges();

    const botoes = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].map((b) =>
      b.textContent?.trim(),
    );
    expect(botoes).toContain('Exportar CSV');
    const csv = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((b) =>
      b.textContent?.includes('CSV'),
    )!;
    expect(csv.disabled).toBe(false);
    http.verify();
  });

  it('"Só abaixo do mínimo" usa o limite do servidor e vai na prévia e na exportação', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Relatorios);
    fixture.detectChanges();
    await fixture.whenStable();
    const tabela = {
      titulo: 'Frequência por aluno',
      periodo: 'x',
      colunas: ['ID'],
      linhas: [['1']],
    };

    const primeira = http.expectOne('/api/v1/relatorios/previa');
    expect(primeira.request.body.abaixoDoMinimo).toBeNull();
    primeira.flush({ tabela, totalLinhas: 1, frequenciaMinima: 80 });
    http.expectOne('/api/v1/relatorios/agendados').flush([]);
    fixture.detectChanges();

    const raiz = fixture.nativeElement as HTMLElement;
    const opcao = raiz.querySelector<HTMLInputElement>('label.abaixo input')!;
    expect(raiz.querySelector('label.abaixo')?.textContent).toContain('Só abaixo de 80%');
    opcao.click();
    fixture.detectChanges();
    await fixture.whenStable();

    const filtrada = http.expectOne('/api/v1/relatorios/previa');
    expect(filtrada.request.body.abaixoDoMinimo).toBe('true');
    filtrada.flush({ tabela, totalLinhas: 1, frequenciaMinima: 80 });
    fixture.detectChanges();

    [...raiz.querySelectorAll('button')].find((b) => b.textContent?.includes('CSV'))!.click();
    const csv = http.expectOne((r) => r.url === '/api/v1/relatorios/frequencia.csv');
    expect(csv.request.params.get('abaixoDoMinimo')).toBe('true');
    http.verify();
  });
});
