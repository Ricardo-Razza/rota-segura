# 0001 · Spring como BFF enxuto sobre a API v1 do CORE

- **Data:** 2026-12-05
- **Situação:** aceita
- **Quem decidiu:** Ricardo e Renan (CORE)

## Contexto

O painel de gestão foi construído sobre a API da PoC, com login, usuários e banco próprios. O projeto pede que a gestão fale só com a API v1 do CORE (ROTAS-8, ROTAS-48), com o login do CORE. Era preciso decidir o papel do backend Spring.

Opções avaliadas:

- **A. BFF enxuto:** o Spring valida o token do CORE pelo JWKS, consome o CORE e entrega ao Angular dados já modelados para cada tela; mantém cache, SSE e exportações.
- **B. Front direto no CORE:** sem backend; perde SSE, cache e exportações e depende de CORS no CORE (ROTAS-82).
- **C. Manter como está e só trocar a leitura:** duplica regras do CORE. Descartada.

## Decisão

**Opção A.** O CORE é a fonte oficial dos dados e das regras; o Spring fica entre o Angular e o CORE para deixar o caminho mais rápido (cache, agregação, SSE) e para controlar o que cada tela recebe.

## Consequências

- Sai do Spring: login próprio, usuários, perfis e escopo próprios, cálculo oficial de frequência e regras que já existem no CORE.
- O Spring vira resource server: valida o JWT RS256 pelo `/.well-known/jwks.json` do CORE e repassa o mesmo token em cada chamada.
- O Angular não chama o CORE direto (exceto, se for decidido, os endpoints de `/auth`).
- Os recursos extras do painel (alertas tratados, relatórios agendados, trajeto e replay do GPS, paradas aprendidas, modo TV, jornada, análises, auditoria) **se mantêm** no Spring, com o banco próprio; só a fonte das entradas muda para o CORE.
- O código Java e os testes existentes são aproveitados; a troca é feita por feature na camada `integration`.
