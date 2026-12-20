# LTG Escolar — Painel de gestão

Painel de gestão escolar que acompanha a **jornada do aluno** no transporte escolar por reconhecimento facial.
Este arquivo é a especificação do projeto. Leia inteiro antes de qualquer tarefa e siga as regras abaixo em todas as sessões.

> **Nome (desde 2026-12-20):** o projeto se chamava Rota Segura e passou a ser **LTG Escolar** (`ltgescolar` nos nomes técnicos). Na tela, nos PDFs e nos e-mails, sempre LTG Escolar.
> Continuam com o nome antigo, de propósito: o repositório, as pastas `rota-segura-api` e `rota-segura-web`, o Docker Compose e a stack do Portainer, o banco `rota_segura`, as variáveis `ROTA_*` e as migrações já aplicadas. Não renomear sem combinar.

> **Direção atual (desde 2026-12-05): migração para a API v1 do CORE.**
> O painel já está pronto sobre a API da PoC. Agora ele passa a falar com a **API v1 do CORE** (Laravel, time do Renan), com o **login do CORE**, e será publicado em `gestao.rotasegurabr.com.br`.
> Estratégia: manter as telas Angular e trocar só a camada de dados (`integration`) e a autenticação, **uma feature por vez**. Enquanto o CORE não tiver o endpoint de uma tela, ela continua lendo a PoC — o sistema nunca fica quebrado.
> Roteiro e ordem do trabalho: quadro Trello `https://trello.com/b/2wRokD4a` (etapas 0 a 8). Plano completo: `Rota Segura · Gestão — Plano de alinhamento com o CORE.pdf`.

---

## 1. Domínio

Cada aluno passa por dois leitores faciais por dia:

1. **Embarque** — leitor instalado no ônibus. O aluno é reconhecido e vinculado ao veículo → estado `EMBARCADO`.
2. **Chegada** — leitor instalado na escola. O aluno é reconhecido de novo → estado `NA_ESCOLA` e presença do dia confirmada.

Estados da jornada do dia: `AGUARDANDO`, `EMBARCADO`, `NA_ESCOLA`, `AUSENTE`, `DIVERGENTE`.

Quebras da sequência geram divergências e alertas:

| Divergência | Quando | Severidade |
| --- | --- | --- |
| `EMBARCOU_SEM_CHEGADA` | Embarcou e não passou no leitor da escola após a janela configurada (padrão 40 min) | Crítico |
| `CHEGOU_SEM_EMBARQUE` | Passou no leitor da escola sem embarque registrado | Info |
| `VEICULO_DIFERENTE_DO_CADASTRO` | Embarcou em veículo diferente do esperado (se o cadastro informar) | Atenção |
| `EMBARQUE_DUPLICADO` | Dois embarques no mesmo dia | Atenção |

No CORE, valores de domínio chegam em **minúsculo** (`atraso`, `sabado_letivo`). Mapeie para os enums internos num único lugar da camada `integration`; nunca compare string solta.

Foco: **painel de gestão referente ao aluno**. Motoristas e responsáveis entram só como contexto.

---

## 2. Arquitetura: Spring como BFF enxuto (decisão de 2026-12-05)

Decidido com o Renan: **opção A**. O backend Spring continua existindo, mas como **BFF enxuto** entre o Angular e o CORE.

```
Angular  ──►  Spring (BFF)  ──►  API v1 do CORE   (fonte oficial)
                          └──►  API da PoC        (só durante a transição, só GET)
```

**O BFF faz:**
- consome a API v1 do CORE e **modela o que o Angular recebe** (DTOs próprios por tela, agregações, junções) — o front não chama o CORE direto;
- valida o JWT do CORE pelo **JWKS** e **repassa o mesmo token** ao CORE em cada chamada (o CORE confere a permissão de novo e responde 403);
- cache (Caffeine), resiliência (Resilience4j), SSE e exportações (CSV/PDF).

**O BFF não faz mais (sai na migração):**
- login, usuários, perfis e escopo próprios → vêm do CORE (`/v1/auth/*`, `/v1/me`, `/v1/usuarios`, `/v1/perfis`);
- regras que são do CORE (cálculo oficial de frequência, cadastros) — **não duplicar regra do CORE no Spring**;
- acesso direto ao banco do CORE — **proibido**, só pela API.

**Recursos extras do painel se mantêm no BFF (decisão de 2026-12-05):** alertas com tratamento, relatórios agendados por e-mail, trajeto e replay do GPS, paradas aprendidas, modo operação (TV), motor da jornada, análises, busca global e auditoria. Continuam no Spring com o **banco próprio (MySQL)**; na migração só trocam a fonte das entradas (PoC → CORE). Ids de usuário gravados passam a ser os do CORE quando o login migrar. Onde o CORE já oferece o mesmo dado (`/v1/veiculos/{id}/percurso`, `/paradas`, `/v1/rastreamento/cercas`), comparar antes de manter cálculo próprio.

**Ambientes:** `rotasegura.razzadev.io` é o ambiente de desenvolvimento e testes do Ricardo (domínio dele); o definitivo será `gestao.rotasegurabr.com.br` (Etapa 8). Domínios e URLs sempre por variável de ambiente, nada fixo no código.

### Fonte por feature (transição)

Cada feature tem um adaptador da PoC e/ou do CORE na camada `integration`, escolhido por configuração (`application.yml`). Ao ligar uma feature no CORE, a tela não muda; quando todas estiverem no CORE, os adaptadores da PoC são removidos (Etapa 8).

- Chave: `rota-segura.fonte.<alunos|presenca|veiculos|dispositivos>: poc | core` (env `ROTA_FONTE_*`). Os serviços só conhecem as interfaces `FonteDe...`; os adaptadores são `...DaPoc` e `...DoCore` (ArchUnit garante).
- Presença, leitores, veículos e alunos se cruzam pelos ids, que são diferentes na PoC e no CORE: a subida do Spring é **barrada** com fontes misturadas, salvo `permitir-mistura: true` (só para testar uma tela). Presença no CORE é barrada até a Etapa 5.
- Records do CORE ficam em `shared/integration/core/recurso`, um por recurso: o cache do `ClienteCore` é por caminho, então todo leitor de `/escolas` (por exemplo) usa o mesmo record.

---

## 3. API v1 do CORE (fonte oficial)

- **OpenAPI:** `docs/core-openapi.json` (cópia versionada; atualizar com `node ferramentas/atualizar-openapi-core.mjs`, ver `docs/README.md`). **Gere os records a partir dele e não invente campos.** Se faltar um campo, pare e pergunte.
- **Homologação:** `https://core-hml.kntsys.com.br/api` (interface do OpenAPI em `/docs/api`, situação pública em `GET /api/v1/situacao`). **Produção:** `https://api.rotasegurabr.com.br` (a confirmar). Base URL sempre por variável de ambiente.
- Base `/api/v1`. Mudança incompatível vira `/api/v2`.
- Listas: `?page=&per_page=` → `{"data":[...],"meta":{...}}`.
- **Erro sempre** `{"erro":{"codigo","mensagem","campos"}}` com 401, 403, 404, 409, 422, 429. O BFF lê esse formato e responde ao Angular **no mesmo formato**.
- Datas ISO 8601 com fuso. Campos em português, snake_case.
- Foto sempre por link temporário (`foto_url`); nunca base64.
- Sem mock no CORE: um endpoint existe quando aparece na homologação. Nos testes do BFF, usar WireMock com stubs derivados do OpenAPI.

### Autenticação

- Login de gestão: `POST /v1/auth/entrar` (e-mail e senha) → JWT de acesso **RS256, 15 min**. Refresh em cookie HttpOnly (cliente navegador) e **rotativo**: `POST /v1/auth/renovar` devolve token e refresh novos; refresh reutilizado encerra a sessão inteira. Saída: `POST /v1/auth/sair` e `/sair-de-todos`.
- Chave pública: `GET https://core-hml.kntsys.com.br/.well-known/jwks.json` (`kid: core-1`). Claims: `iss` (URL do CORE), `aud` (hoje `core`, `transporte`), `sub`, `sid`, `tipo`, `perfis`, `permissoes`, `rede_id`, `escolas`.
- `GET /v1/me` devolve usuário, rede, perfis (`codigo`, `escopo`, `escola`), escolas e **permissões** (strings como `alunos.ver`, `alunos.dados_sensiveis`, `frequencia.ajustar`, `leitores.gerenciar`, `usuarios.gerenciar`, `transporte.ver`, `operacao.ver`). **Menu e rotas do Angular saem das permissões**; o servidor decide de novo a cada chamada.
- **Decidido (2026-12-05):** o login passa **pelo BFF**: o Spring chama `/auth/*` do CORE com `cliente=aplicativo` e guarda o refresh num cookie HttpOnly do próprio domínio do painel, sem gravar nada no banco. O Angular só fala com o Spring.
- **Transição:** o BFF aceita o token antigo (HS256) e o do CORE (RS256, `DecodificadorDeTokens`, JWKS em `ROTA_CORE_JWKS_URI`; exige `iss`, `aud` contendo `ROTA_CORE_JWT_AUDIENCIA`, `tipo=gestao`). Os perfis do CORE passam pela **ponte temporária** `PonteDePerfisCore` (`admin_rede`→ADMIN, `secretaria`→SECRETARIA, `gestor_escolar`→DIRETOR, `monitor_onibus`→MONITOR por escolas), que sai no card de permissões.
- **Login pelo CORE (`LoginPeloCore` + `AuthDoCore`):** ligado quando `ROTA_CORE_JWKS_URI` está configurado. `/api/v1/auth/login|refresh|logout|me` continuam os mesmos para o Angular; por baixo, o BFF chama `/auth/entrar|renovar|sair` e `/me` do CORE. Recusa do refresh (vencido ou reutilizado) vira `sessao_expirada` e o interceptor manda para o login.
- **Permissões no front:** `/auth/me` devolve `permissoes` (do token do CORE; no login antigo, `Perfil.permissoes()`). Menu (`DESTINOS`) e rotas (`permissaoGuard`) usam a mesma permissão por área: escolas.ver, transporte.ver, alunos.ver, frequencia.ver (presença, jornada, análises, relatórios), notificacoes.ver (alertas), operacao.ver (modo TV). O backend ainda decide pelo `Perfil` da ponte.
- Perguntas em aberto: o `aud` do painel de gestão (hoje vale `core`); o formato da resposta de `/auth/entrar` e `/auth/renovar` (o OpenAPI diz só "object"; o BFF lê `access_token`, `refresh_token`, `expires_in`).

### Escritas

A API do CORE aceita escrita (cadastros, matrículas, leitores, usuários). **O BFF pode chamar POST/PATCH/DELETE do CORE** quando o card do Trello pedir, sempre com o token do usuário e tratando 403/409/422.

---

## 4. API da PoC (adaptador de transição — somente GET)

Continua valendo **só para o adaptador da PoC**, até cada feature migrar para o CORE. **Nenhuma escrita na PoC.**

| Recurso | Rotas |
| --- | --- |
| Presença | `GET /api/presenca_escolar` (paginada), `GET /api/presenca_escolar/{id}`, `GET /api/presenca_escolar/obter-notificacoes`, `GET /api/presenca_escolar/dados`, `GET /api/presenca_escolar/kpis` |
| Alunos | `GET /api/alunos` (paginada), `GET /api/alunos/{id}`, `GET /api/alunos/sincronizar`, `GET /api/alunos/kpi/{id}` |
| Leitores faciais | `GET /api/dispositivos_faciais` (paginada), `GET /api/dispositivos_faciais/{id}` |
| Responsáveis | `GET /api/responsaveis` (paginada), `GET /api/responsaveis/{id}` |
| Veículos | `GET /api/veiculos` (paginada), `GET /api/veiculos/{id}/dados` (última posição do rastreador; só o bloco `localizacao` é lido) |

Detalhes que seguem valendo no adaptador da PoC:
- Itens de `/api/dispositivos_faciais` chegam com todos os campos como string; converter com segurança, aceitando nulo/vazio.
- `tipo_de_uso_dispositivo_id` define embarque (veículo) ou chegada (escola); valores mapeados em `application.yml`, nada fixo no código. Tipo desconhecido gera alerta de configuração e o evento é ignorado.
- GPS: `GET /api/veiculos/{id}/dados` a cada 5 s, só o bloco `localizacao` (formato Traccar). O bloco `alunos_na_rota` **não é lido**. `GET /api/veiculos/{id}/localizacao` não é usada.

---

## 5. Stack

**Backend (BFF)** — `rota-segura-api/`
- Java 21, Spring Boot 3.5, Maven
- MySQL 8.4 + Flyway (banco próprio dos recursos extras; ver seção 2)
- Spring Security como resource server (JWT do CORE via JWKS)
- RestClient, Resilience4j, Caffeine, springdoc-openapi
- JUnit 5, Mockito, WireMock, Testcontainers, ArchUnit, JaCoCo (≥ 80% em `domain` e `application`)

**Frontend** — `rota-segura-web/`
- Angular 22: standalone components, signals, zoneless, lazy loading por feature
- ngx-echarts (gráficos), Leaflet (mapa, tiles OpenStreetMap por padrão)
- SSE (EventSource) para tempo real
- Playwright (e2e)

**Infra**: Docker multi-stage, docker-compose (api + banco + web), GitHub Actions.

---

## 6. Regras inegociáveis

1. **LGPD — dados de menores.** Nunca logar nome, CPF, foto, telefone ou e-mail: logar só IDs. Nunca colocar dado pessoal em URL/query string. Filtro no Logback removendo padrões de CPF, telefone e e-mail. **Nunca logar o token** do CORE.
2. **Somente dados fictícios** em testes, seeds, exemplos, prints e commits. Nunca copiar dados reais (da PoC ou do CORE) para o repositório.
3. **Nenhuma chave no código** (API, mapa, e-mail, tokens): sempre variável de ambiente. Fornecer `.env.example`.
4. **API da PoC: somente GET.** API do CORE: escrita permitida conforme seção 3. **Nada de acesso direto ao banco do CORE.**
5. Fotos nunca em base64 no JSON: usar o `foto_url` temporário do CORE (ou, na PoC, URL assinada de 5 min de endpoint autenticado).
6. Dados sensíveis (gênero, raça, deficiência) só agregados, só para quem tem a permissão `alunos.dados_sensiveis`, e suprimindo grupos com menos de 5 alunos.
7. Todo código vem com testes. Não marque card como concluído com testes falhando ou CI vermelho.
8. Arquitetura por feature, camadas `integration` → `domain` → `application` → `web`. `web` nunca acessa `integration` direto (validar com ArchUnit). Records para DTOs.
9. Não duplicar no BFF regra que é do CORE. Se a tela precisa de um dado que o CORE não dá, pergunte antes de calcular no Spring.
10. Responda e comente em português. Nomes de código podem ser em português (domínio) seguindo o padrão já usado.
11. **Fluxo de git:** trabalho na branch `migracao/core-v1` (ou branches dela), **uma PR por card do Trello**, nada vai para o `main` sem CI verde. Commits e PRs **sem** linha de atribuição ao Claude.
12. Antes de cada card: apresente um plano curto e espere aprovação. Ao fim: liste o que foi feito, como rodar e como testar.

---

## 7. Identidade visual

Manter o padrão das telas atuais do sistema:
- Fonte da verdade: **Sistema de Cores LTG Escolar (Design System v0.1)**, aplicado em `rota-segura-web/src/styles.css`. Componentes usam sempre o token, nunca o hex literal.
- Marca (derivada do logo): verde `#2F8A44` (primária: confirmar/avançar), azul `#1D54A8` (secundária: navegação, links, mapas), amarelo `#F8C807` (acento pontual, sempre com texto escuro), teal `#2EA482` (apoio). Proporção 60% neutro · 30% verde+azul · 10% amarelo.
- Tema escuro padrão: fundo `#07111F`, superfície `#0F1C30`, elevada `#142440`, borda `#1F2F48`, texto `#EEF2F8` / secundário `#AEBAC9`; marca `#6FC285`. Tema claro alternável: fundo `#F4F6F8`, superfície `#FFFFFF`, borda `#E2E7ED`, texto `#0F1D33` / secundário `#4A5668`.
- Semânticas (claro / escuro): sucesso `#2F8A44`/`#6FC285`, info `#1D54A8`/`#7FA6EC`, atenção `#D8AA00`/`#FFDB47`, crítico `#CF2E2E`/`#FF6B6B`. Texto em âmbar no tema claro usa `--atencao-texto` `#7A5F00` (AA).
- Tipografia: Plus Jakarta Sans (interface) e JetBrains Mono (valores técnicos). Logo: `rota-segura-web/public/logo.svg` (só o símbolo), acompanhado do nome "LTG" em azul e "Escolar" em verde.
- Menu lateral recolhível com grupos **OPERACIONAL** (Dashboard, Presença, Jornada, Veículos, Alertas) e **GESTÃO** (Alunos, Relatórios); rodapé com usuário, perfil, troca de tema e sair. Com o CORE, cada item aparece conforme as permissões do `/v1/me`.
- Filtros globais no topo (ano letivo, escola, ano escolar, turma) guardados num store e refletidos na URL.
- Todo card trata quatro estados: **carregando, vazio, erro (com "tentar de novo") e desatualizado**.
- Acessibilidade AA, navegação por teclado, i18n pt-BR.

### Problemas que NÃO podem voltar

| Tela | Problema | Correção |
| --- | --- | --- |
| Dashboard | Card preso no skeleton de carregamento | Estados de erro/vazio com timeout e retry |
| Dashboard | Infantil e Fundamental com a mesma média de frequência | Cálculo por etapa + teste que falha se repetir |
| Dashboard | Rótulos do eixo X sobrepostos; donuts sem valores; linha de média sem rótulo | Abreviar com tooltip; valor e % na legenda; rotular a média |
| Dashboard | Gráficos sensíveis visíveis a todos | Regra 6 |
| Presença | Diz "atualiza a cada 60 s" mas mostra "há 2h" | Indicador real de conexão SSE e aviso de dados atrasados |
| Presença | Tendência inclui fim de semana | Só dias letivos |
| Veículos | Mapa com marca d'água "API KEY REQUIRED" | OSM por padrão; outro provedor só com chave em env |
| Veículos/Alertas | 95% de lotação e 0 alertas | Regra de lotação consistente |
| Alertas | Alertas duplicados, placa no texto diferente da etiqueta, texto fixo de teste | Deduplicação; mensagem gerada a partir dos dados |
| Alertas | Verificados contando como críticos | Contadores só de alertas abertos |
| Relatórios | Exportação bloqueada até escolher datas | "7 dias" pré-selecionado + prévia |

---

## 8. Plano de trabalho

As fases 1 a 5 do plano original (fundação, jornada, operação, gestão, entrega sobre a PoC) estão concluídas e publicadas.
O trabalho agora segue as **etapas do Trello**, na ordem:

0. Preparação (OpenAPI no repo, acesso à homologação, decisões com o Renan, este arquivo, branch)
1. Fundação na API v1: `ClienteCore`, formato de erro, valores de domínio, fonte por feature, WireMock, primeira tela (`/v1/situacao`)
2. Identidade: login pelo CORE, JWKS no BFF, menu por permissão, usuários e perfis, remover login próprio
3. Cadastros: escolas, turmas e turnos, calendário, alunos com foto, matrículas, responsáveis
4. Leitores: lista, pendências, testar, vincular, reenviar
5. Frequência (aguarda CORE) · 6. Frota e rotas (aguarda Transporte; parte já existe em `/v1/rastreamento` e `/v1/veiculos/{id}/*`) · 7. Carteirinha e vídeo · 8. Virada (remover PoC, limpar banco, deploy em `gestao.rotasegurabr.com.br`)

---

## 9. Checklist antes de cada PR

- [ ] DTOs/records gerados de `docs/core-openapi.json` (ou do Swagger da PoC), sem campos inventados
- [ ] Nenhuma escrita na API da PoC; nenhum acesso ao banco do CORE
- [ ] Erros do CORE tratados e devolvidos no formato `{"erro":{...}}`
- [ ] Nenhum dado real de aluno em código, testes, seeds, prints ou logs; nenhum token em log
- [ ] Todo card com estados carregando, vazio, erro e desatualizado
- [ ] Menu e ações respeitam as permissões do `/v1/me` (teste passando)
- [ ] Infantil e Fundamental com médias calculadas separadamente (teste passando)
- [ ] Alertas sem duplicatas; contadores só de abertos
- [ ] Chaves e tokens apenas em variáveis de ambiente
- [ ] CI verde
