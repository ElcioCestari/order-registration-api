# order-registration-api

Backend de um e-commerce de estudo (Java 21, Spring Boot 4.1, MongoDB, Redis). Frontend irmão:
`../order-registration-frontend` (Angular 13). Contrato completo: Swagger em `/swagger-ui.html`.

## Comandos

- `./mvnw clean verify` — testes + Checkstyle (é o que o CI roda). A maioria dos testes usa Testcontainers
  (MongoDB + Redis): precisa de Docker.
- `./mvnw test -Dtest='*UnitTest'` — só os que não usam banco.
- `docker compose up -d mongodb redis` + `ADMIN_USERNAME=admin ADMIN_PASSWORD=... ./mvnw spring-boot:run` — API local.
  A aplicação **não sobe sem Redis**.

## Arquitetura (ADR-0001, docs/adr/)

Monólito modular com Spring Modulith: `identity`, `catalog`, `inventory`, `ordering`, `payment`, `shared`.

- Um módulo só usa a API pública de outro (interfaces/classes na raiz do pacote do módulo, ex. `ProductCatalog`,
  `StockReservations`, `OrderPayments`, `UserDirectory`). **Nunca** o repositório de outro módulo.
- Dependências permitidas ficam em `package-info.java` de cada módulo (`@ApplicationModule(allowedDependencies=...)`).
  `ModularityTest` quebra o build se um limite for violado.
- Dentro do módulo: `controllers/` (+ `controllers/docs/*Swagger`), `services/`, `repositories/` (`*Custom` + `*CustomImpl`
  para operações atômicas), `domain/entities/`, `dtos/`, `mappers/`.

## Regras de negócio que não são óbvias

- Preço, total e cliente vêm do servidor; o request de pedido leva só `productId`/`quantity`.
- `POST /orders` exige `Idempotency-Key` (UUID novo por compra; mesma chave = retentativa). 422 = mesma chave com itens
  diferentes; 409 = a primeira requisição ainda está rodando.
- Reserva de estoque e pagamento **não usam transação** (ADR-0002): usam compensação exata, com `holds` por pedido no
  documento de estoque. Rotinas a cada minuto reconciliam: pagamento decidido, pedido expirado (15 min), reserva
  órfã e reserva interrompida. Não troque por `@Transactional` sem ler o ADR-0002.
- Pagamento é simulado; o resultado vem só de `PAYMENT_SIMULATOR_RESULT`, nunca do request.
- Autorização: HTTP Basic; tudo que não está listado no README é negado (`SecurityConfig`, `AuthorizationRulesTest`).

## Convenções

- Commits em inglês, Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `style:`, `chore:`).
- Uma branch por PR pequeno (`feat/...`, `fix/...`), merge via Pull Request no `main`. Não commitar direto no `main`.
- Checkstyle (`checkstyle.xml`) falha o build: respeite limite de linha e nomes.
- Testes de integração acompanham toda mudança de comportamento; testes sem banco terminam em `UnitTest`.
- Decisão de arquitetura nova → ADR em `docs/adr/` (decisão aceita não se edita; um novo ADR a substitui).
- Texto de código/commits em inglês; README de `local/` e docs de domínio em português.

## Plano e estado atual

O plano de evolução incremental (16 passos da API, decisões D1–D12, propostas por passo) vive num doc do Claude:
https://claude.ai/artifact/CeQJfczr567wX8EYaT19SA (privado; a tabela "Sequência de passos" tem o status de cada um).
Plano do frontend: `../order-registration-frontend/FRONTEND_EVOLUTION_PLAN.md`.

- Forma de trabalho: um conceito por passo, refatoração nunca junto com mudança de comportamento, relatório ao fim
  (arquivos, decisões, testes, pendências) e pausa para revisão antes do próximo passo.
- Estado (atualizar a cada PR), em 2026-12-22: **API: passos 1–16 concluídos** (último: ADR-0002) e **frontend: etapas 0–5
  concluídas** (Angular 22). Primeira rodada de QA feita e corrigida (limites de `size`, validação de preço e nome, o único
  ADMIN não pode ser excluído nem rebaixado, mensagens de validação sempre em pt-BR, TTL de 10 min no cache).
- Observabilidade: itens 1 (health, probes, logs JSON) e 2 (métricas em `/actuator/prometheus`, incluindo as de negócio,
  listadas no README), 3 (traces: `traceId` nos logs; exportação OTLP, endereço em `OTLP_TRACES_ENDPOINT`) e a parte de traces
  do 4 (Collector e Grafana LGTM no `docker-compose`) feitos; próximo: métricas e logs no Collector, um PR cada.
- QA: o agente `qa` (`~/.claude/agents/qa.md`, fora do repositório) valida o comportamento do sistema rodando; a suíte e o
  histórico ficam em `~/projetos/my/orderregistration/qa/suite.md`. O smoke automatizado roda local: `npm run e2e:smoke` no
  front (sem job de CI ainda, não há ambiente). Ambiente de teste: API na 8081, banco descartável, front na 4300; nunca a
  8080 nem o banco `order-registration` do desenvolvimento. O Redis é compartilhado e o cache não é por banco.

### Próximos passos (em ordem de prioridade; um conceito por PR, proposta antes de implementar)
1. **Observabilidade, agnóstica de fornecedor** (pedido do dono, alvo: rodar na Azure usando as ferramentas dela sem
   prender o código a ela). **Quem implementa é o dono, para aprender o tema**; o Claude explica, sugere o próximo passo,
   tira dúvidas e revisa o PR, mas não escreve o código dessa frente, salvo se o dono pedir (no item 2 o dono começou e pediu ao Claude para terminar). Direção: OpenTelemetry/OTLP +
   Micrometer, Collector entre a aplicação e o destino, logs JSON com `traceId`/`spanId`, health probes. Ordem sugerida, um
   PR por item: (1) actuator com health e probes (liberar só o health no Spring Security) e logs JSON com `traceId`;
   (2) métricas com Micrometer, incluindo as de negócio (pedidos, pagamentos, reservas, reconciliações); (3) traces e
   exportação OTLP; (4) Collector e Grafana (LGTM) no `docker-compose` para ver tudo local; (5) configuração do Collector para
   Azure Monitor; (6) traces do navegador no front; (7) casos de observabilidade na suíte do QA. Decisões abertas: Container
   Apps ou AKS, pilha local (Grafana LGTM ou Jaeger e Prometheus), logs só em stdout ou também por OTLP.
2. **Categoria como cadastro do ADMIN** (D5): API (coleção, `/admin/categories`, produto por id, migração idempotente) e
   front (tela de categorias, formulário lendo da API). Proposta pronta, aguarda as decisões do dono.
3. **JWT** no lugar de HTTP Basic (depois da categoria; mexe em login, interceptor do front e E2E).
4. Absorver `order-registration-user-api` no módulo Identity e arquivá-la.
5. Mensageria/Outbox (Fase 4 da especificação) e o restante das Fases 5–6.
6. Dívida do front (PR próprio, sem mudança de comportamento): Karma para `@angular/build:karma`, OnPush/standalone,
   avisos de budget de CSS (home e cart).
7. Testes: casos `@full` do E2E (pagamento recusado, expiração, paginação do catálogo) e um job de CI quando houver ambiente.

## Branch `local/run-without-docker`

Contém só o paliativo para rodar sem Docker (`local/`, `application-local.yml`, `.run/`). **Não vai para o `main`.**
Mantenha com `git rebase main`. Não faça trabalho de feature nela.
