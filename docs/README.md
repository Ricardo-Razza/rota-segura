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
