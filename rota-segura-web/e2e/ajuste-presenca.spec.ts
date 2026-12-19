import { expect, test } from '@playwright/test';
import { simularApi } from './api-simulada';

/** Ajuste manual da presença na ficha do aluno: grava, mostra quem ajustou e desfaz. Dados fictícios. */
test('ajusta uma falta para atraso com observação e desfaz', async ({ page }) => {
  await simularApi(page);
  // Primeiro dia do ano corrente que não é fim de semana: existe em qualquer data em que o teste rode.
  const ano = new Date().getFullYear();
  const d = new Date(ano, 0, 1);
  while (d > new Date() || d.getDay() === 0 || d.getDay() === 6) {
    d.setDate(d.getDate() + 1);
  }
  const dois = (n: number) => String(n).padStart(2, '0');
  const data = `${ano}-${dois(d.getMonth() + 1)}-${dois(d.getDate())}`;
  let ajuste: { situacao: string; observacao: string; minutos_atraso?: number } | null = null;

  await page.route(/\/api\/v1\/alunos\/\d+\/jornadas(\?.*)?$/, (rota) => {
    const url = new URL(rota.request().url());
    const dentro = data >= url.searchParams.get('inicio')! && data <= url.searchParams.get('fim')!;
    const situacao = ajuste?.situacao ?? 'ausente';
    return rota.fulfill({
      json: !dentro
        ? []
        : [
            {
              alunoId: 101,
              data,
              estado: situacao === 'ausente' ? 'AUSENTE' : 'NA_ESCOLA',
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
                situacao,
                minutosAtraso: ajuste?.minutos_atraso ?? null,
                primeiraLeitura: null,
                ajustada: ajuste !== null,
              },
            },
          ],
    });
  });
  await page.route(/\/api\/v1\/core\/frequencia\/55(\/desfazer)?$/, (rota) => {
    const pedido = rota.request();
    if (pedido.method() === 'PATCH') {
      ajuste = pedido.postDataJSON();
    } else if (pedido.method() === 'POST') {
      ajuste = null;
      return rota.fulfill({ json: { data: [], aviso: null } });
    }
    return rota.fulfill({
      json: {
        data: {
          id: 55,
          observacao: ajuste?.observacao ?? null,
          ajustado_em: `${data}T10:00:00`,
          ajustado_por: { id: 1, nome: 'Gestora Fictícia' },
        },
      },
    });
  });

  await page.goto('/login');
  await page.getByLabel('Login').fill('gestora.ficticia');
  await page.getByLabel('Senha').fill('senha-de-teste');
  await page.getByRole('button', { name: /entrar/i }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Resumo da rede' })).toBeVisible();
  await page.goto('/alunos/101');

  const calendario = page.locator('rs-calendario-historico');
  await calendario.getByRole('button', { name: 'Jan', exact: true }).click();
  await expect(calendario.locator('.celula--estado')).toHaveAccessibleName(/: Ausente$/);

  await calendario.getByRole('button', { name: 'Ajustar presença' }).click();
  const gaveta = page.getByRole('dialog');
  await gaveta.getByRole('button', { name: 'Atraso' }).click();
  await gaveta.getByLabel('Minutos de atraso').fill('15');
  await gaveta.getByLabel('Observação').fill('Chegou com o responsável');
  await gaveta.getByRole('button', { name: 'Salvar ajuste' }).click();

  await expect(gaveta).toBeHidden();
  await expect(calendario.locator('.celula--estado')).toHaveAccessibleName(
    /: Na escola, Atraso de 15 min, Ajustado manualmente$/,
  );
  await expect(calendario.getByText('Gestora Fictícia')).toBeVisible();
  await expect(calendario.getByText('Chegou com o responsável')).toBeVisible();

  page.once('dialog', (d) => d.accept());
  await calendario.getByRole('button', { name: 'Desfazer ajuste' }).click();
  await expect(calendario.locator('.celula--estado')).toHaveAccessibleName(/: Ausente$/);
  await expect(calendario.getByRole('button', { name: 'Desfazer ajuste' })).toHaveCount(0);
});
