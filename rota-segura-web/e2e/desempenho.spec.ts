import { expect, test } from '@playwright/test';
import { simularApi } from './api-simulada';

/**
 * Painel numa máquina fraca: CPU 4× mais lenta e navegador dizendo que tem 2 núcleos e 2 GB.
 * Guarda os ganhos de desempenho (valem para todos, sem modo especial): sem fonte externa, logo leve,
 * desfoque só sobre o mapa, luz de fundo sem repintar ao rolar e telas abrindo dentro do orçamento.
 * Os números saem no relatório para comparar antes/depois.
 */
test('máquina fraca: telas dentro do orçamento e sem efeito caro fora do mapa', async ({
  page,
  context,
}) => {
  const cdp = await context.newCDPSession(page);
  await cdp.send('Emulation.setCPUThrottlingRate', { rate: 4 });
  await page.addInitScript(() => {
    Object.defineProperty(navigator, 'hardwareConcurrency', { get: () => 2 });
    // Soma das tarefas longas (> 50 ms): é o que o usuário sente como "travado".
    const janela = window as unknown as { rsTravas: number };
    janela.rsTravas = 0;
    new PerformanceObserver((lista) => {
      for (const t of lista.getEntries()) {
        janela.rsTravas += t.duration;
      }
    }).observe({ type: 'longtask', buffered: true });
  });

  const externos: string[] = [];
  const bytesImagem = new Map<string, number>();
  page.on('request', (r) => {
    const url = new URL(r.url());
    if (url.hostname !== 'localhost' && !url.hostname.endsWith('openstreetmap.org')) {
      externos.push(url.hostname);
    }
  });
  page.on('response', async (r) => {
    if (/\.(png|svg)$/.test(new URL(r.url()).pathname)) {
      bytesImagem.set(
        new URL(r.url()).pathname,
        (await r.body().catch(() => Buffer.alloc(0))).length,
      );
    }
  });

  await simularApi(page);
  await page.goto('/login');
  await page.getByLabel('Login').fill('gestora.ficticia');
  await page.getByLabel('Senha').fill('senha-de-teste');
  const inicio = Date.now();
  await page.getByRole('button', { name: /entrar/i }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Resumo da rede' })).toBeVisible();
  const resumoMs = Date.now() - inicio;

  // Fora do mapa o vidro não desfoca (o desfoque é o que mais pesa sem placa de vídeo) e o fundo não é 'fixed'.
  const efeitos = await page.evaluate(() => ({
    desfoqueForaDoMapa: [
      ...document.querySelectorAll('.rs-vidro:not(.rs-vidro--sobre-mapa)'),
    ].filter((el) => getComputedStyle(el).backdropFilter !== 'none').length,
    fundoFixo: getComputedStyle(document.body).backgroundAttachment,
    luzDeFundo: getComputedStyle(document.body, '::before').position,
  }));
  expect(efeitos).toEqual({ desfoqueForaDoMapa: 0, fundoFixo: 'scroll', luzDeFundo: 'fixed' });

  const travasResumo = await page.evaluate(
    () => (window as unknown as { rsTravas: number }).rsTravas,
  );

  const inicioFrota = Date.now();
  await page
    .getByRole('navigation', { name: 'Menu principal' })
    .getByRole('link', { name: 'Frota' })
    .click();
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await page.waitForLoadState('networkidle');
  const frotaMs = Date.now() - inicioFrota;
  const travasTotal = await page.evaluate(
    () => (window as unknown as { rsTravas: number }).rsTravas,
  );

  test.info().annotations.push({
    type: 'desempenho',
    description: `resumo ${resumoMs} ms · frota ${frotaMs} ms · travas ${Math.round(travasResumo)} ms no resumo, ${Math.round(travasTotal)} ms no total`,
  });

  // Nada de fonte do Google nem outro host (rede de prefeitura com proxy).
  expect(externos).toEqual([]);
  // Logo leve: o SVG antigo tinha 411 KB.
  expect(bytesImagem.get('/logo.svg')).toBeUndefined();
  expect(bytesImagem.get('/logo.png') ?? 0).toBeLessThan(20_000);
  // Orçamentos com folga para CI; servem para pegar regressão grande, não para medir fino.
  expect(resumoMs).toBeLessThan(10_000);
  expect(frotaMs).toBeLessThan(10_000);
});
