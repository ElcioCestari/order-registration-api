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
- Estado (atualizar a cada PR): **API: passos 1–16 concluídos** (último: ADR-0002), mais PRs #39 e #40.
  **Frontend em andamento** (etapa 3, jornada de compra): 3.5 pagamento. Depois 3.6, 3.7 e a etapa 4 (admin).
  Novos trabalhos na API só depois do front, salvo bug.
- Fora da sequência, "para o momento apropriado": categoria como cadastro do ADMIN, JWT, absorver
  `order-registration-user-api` no módulo Identity, mensageria/Outbox, observabilidade.

## Branch `local/run-without-docker`

Contém só o paliativo para rodar sem Docker (`local/`, `application-local.yml`, `.run/`). **Não vai para o `main`.**
Mantenha com `git rebase main`. Não faça trabalho de feature nela.
