# rota-segura-web

Frontend do painel Rota Segura (Angular 22, standalone, signals, zoneless). Visão geral, variáveis e
limitações no [README da raiz](../README.md).

## Comandos

| Comando | O que faz |
| --- | --- |
| `npx ng serve --proxy-config proxy.conf.json` | Desenvolvimento em <http://localhost:4200>, `/api` → `localhost:8080` |
| `npx ng test --watch=false` | Testes unitários (Vitest) |
| `npx ng build --configuration production` | Build de produção em `dist/rota-segura-web/browser` |
| `npm run e2e` | Playwright com backend simulado (`e2e/api-simulada.ts`, só dados fictícios) |
| `npx prettier --check "src/**/*.{ts,html}"` | Formatação (também roda no CI) |

## Estrutura

- `src/app/core`: autenticação (JWT em memória e refresh por cookie), interceptors, SSE, toasts, tema, filtros globais e cliente do painel (`api/painel-api.service.ts`).
- `src/app/shared`: design system (`kpi-card`, `chart-card` com 4 estados, `status-badge`, `data-table`, `date-range-picker`, `filter-chips`), gráficos com o tema dos tokens e formatação pt-BR.
- `src/app/features`: dashboard, presença, jornada, veículos e leitores, alertas, alunos, relatórios e modo operação (`/operacao`), todos com lazy loading.
- `src/styles.css`: tokens do Sistema de Cores Rota Segura (tema escuro e claro). Os componentes usam sempre o token, nunca o hex.

## App no celular (PWA)

O painel é um PWA: no Chrome do Android, menu ⋮ → **Instalar app**. O service worker do Angular
(`ngsw-config.json`, só no build de produção) guarda apenas o shell estático (index, js, css, ícones).
**Nada de `/api/**` vai para o cache**: são dados de menores, sessão e o SSE. Sem rede, o app abre o shell
e mostra a faixa "Sem conexão".

Os ícones (`public/icons/`) saem do `public/logo.svg` sobre o fundo do tema escuro, com o logo dentro da
área segura do ícone adaptável (maskable).

Para testar localmente: `npx ng build --configuration production` e sirva `dist/rota-segura-web/browser`
em `localhost` (o service worker exige HTTPS ou localhost). No DevTools → Application → Manifest, o
painel deve aparecer como instalável.

## APK Android (TWA)

O APK é uma Trusted Web Activity gerada pelo [Bubblewrap](https://github.com/GoogleChromeLabs/bubblewrap):
o app abre o painel publicado dentro do próprio Chrome, em tela cheia. Por isso o login (cookie HttpOnly
de refresh, `SameSite=Strict`, no domínio do painel) funciona igual ao navegador, e não há código Android
no repositório.

Pré-requisito: o painel com o manifest já publicado em `https://$DOMINIO` (hoje `rotasegura.razzadev.io`).
Na primeira execução o Bubblewrap baixa o JDK 17 e o Android SDK (~1 GB).

1. Numa pasta **fora do repositório** (ela vai guardar a keystore):

   ```bash
   npx @bubblewrap/cli init --manifest https://$DOMINIO/manifest.webmanifest
   ```

   Responda: pacote (ex.: `br.com.rotasegura.gestao`), nome, e crie a keystore (`android.keystore`).
   Guarde a keystore e as senhas num cofre: sem elas não dá para publicar atualizações.

2. Gerar o APK assinado (`app-release-signed.apk`):

   ```bash
   npx @bubblewrap/cli build
   ```

   As senhas podem vir de `BUBBLEWRAP_KEYSTORE_PASSWORD` e `BUBBLEWRAP_KEY_PASSWORD`, nunca de arquivo versionado.

3. Vincular o app ao domínio: pegue o SHA-256 do certificado

   ```bash
   keytool -list -v -keystore android.keystore -alias android
   ```

   e configure no ambiente do container `web` (Portainer ou `.env`): `TWA_PACOTE` e `TWA_SHA256`. O nginx
   passa a servir `https://$DOMINIO/.well-known/assetlinks.json`. Sem esse vínculo o app ainda abre, mas
   com a barra de endereço do Chrome no topo.

4. Instalar no celular: `adb install app-release-signed.apk` (ou copie o arquivo e abra no aparelho).

Ao trocar de domínio (`gestao.rotasegurabr.com.br` na Etapa 8), rode `npx @bubblewrap/cli update` com o
novo manifest, gere o APK de novo e configure as mesmas variáveis no novo ambiente.
