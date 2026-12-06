# docs

## core-openapi.json

Cópia do OpenAPI da API v1 do CORE (Laravel), gerado do código pelo próprio CORE.
É a fonte para os DTOs (records) do adaptador do CORE e para os stubs do WireMock.
Não inventar campos: se faltar algum, perguntar ao time do CORE.

- Origem: `https://core-hml.kntsys.com.br/docs/api.json` (homologação; a interface fica em `/docs/api`)
- Versão guardada: veja `info.version` no arquivo (formato `AAAA.MM.DD-<commit>`); a data do download fica no histórico do git.

### Como atualizar

```bash
node ferramentas/atualizar-openapi-core.mjs
git diff --stat docs/core-openapi.json
```

O JSON é público, não precisa de token. Para outra origem (ex.: produção), passe a URL como argumento.
Faça commit da atualização separado de mudanças de código, com a versão na mensagem.

### Testes de contrato

`ContratoCoreTest` (em `rota-segura-api`) confere o painel contra este arquivo:

- cada campo lido pelos records de `shared/integration/core/recurso` existe no OpenAPI, com tipo compatível;
- os endpoints usados existem;
- stubs do WireMock são gerados do OpenAPI na hora do teste e os adaptadores `...DoCore` precisam lê-los.

Onde o OpenAPI está errado ou incompleto (conferido na homologação), a correção fica na tabela `CORRECOES` do
teste, com o motivo. Ao corrigirem o OpenAPI no CORE, a entrada sai da tabela.

O workflow `.github/workflows/contrato-core.yml` baixa o OpenAPI **atual** da homologação e roda esses testes em
cada PR e todo dia útil: se o CORE mudar um campo que o painel usa, ele fica vermelho.

### Rodar o painel contra a homologação

`SPRING_PROFILES_ACTIVE=hml`, com `ROTA_CORE_TOKEN` e as fontes `ROTA_FONTE_*` no `.env` (ver `.env.example`).
