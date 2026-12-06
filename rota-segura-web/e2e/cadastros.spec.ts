import { expect, test } from '@playwright/test';
import { simularApi } from './api-simulada';

/** Cadastro pelo repasse ao CORE (dados fictícios): abrir Cadastros, criar uma escola e vê-la na lista. */
test('cadastra uma escola pelo painel', async ({ page }) => {
  const api = await simularApi(page);
  await page.goto('/login');
  await page.getByLabel('Login').fill('gestora.ficticia');
  await page.getByLabel('Senha').fill('senha-de-teste');
  await page.getByRole('button', { name: /entrar/i }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Resumo da rede' })).toBeVisible();

  await page
    .getByRole('navigation', { name: 'Menu principal' })
    .getByRole('link', { name: 'Cadastros' })
    .click();
  await expect(page.getByRole('heading', { level: 1, name: 'Escolas e turmas' })).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Escola Modelo Fictícia' })).toBeVisible();

  await page.getByRole('button', { name: 'Nova escola' }).click();
  const gaveta = page.getByRole('dialog', { name: 'Nova escola' });
  await gaveta.getByLabel('Nome').fill('Escola Nova Fictícia');
  await gaveta.getByLabel('Bairro (opcional)').fill('Praia');
  await gaveta.getByRole('button', { name: 'Salvar' }).click();

  await expect(page.getByRole('cell', { name: 'Escola Nova Fictícia' })).toBeVisible();
  expect(api.chamadas).toContain('POST /core/escolas');
});
