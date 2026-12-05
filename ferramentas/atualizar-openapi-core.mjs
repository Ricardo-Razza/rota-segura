// Baixa o OpenAPI da API v1 do CORE e grava em docs/core-openapi.json.
// Uso: node ferramentas/atualizar-openapi-core.mjs [url]
// Padrão: homologação. O JSON é público; o token só é exigido nas chamadas da API.
import { writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';

const url = process.argv[2] ?? 'https://core-hml.kntsys.com.br/docs/api.json';
const destino = fileURLToPath(new URL('../docs/core-openapi.json', import.meta.url));

const resposta = await fetch(url);
if (!resposta.ok) {
  console.error(`Falha ao baixar ${url}: HTTP ${resposta.status}`);
  process.exit(1);
}
const spec = await resposta.json();
await writeFile(destino, JSON.stringify(spec, null, 2) + '\n');
console.log(`OK: ${spec.info?.title} ${spec.info?.version} · ${Object.keys(spec.paths ?? {}).length} caminhos → docs/core-openapi.json`);
