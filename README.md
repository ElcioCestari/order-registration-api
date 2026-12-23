# order-registration-api

Backend of **Order Registration**, a small shop with orders, stock and simulated payment. The web app is
[order-registration-frontend](https://github.com/ElcioCestari/order-registration-frontend).

It is a study project that takes production concerns seriously, built around one question: **how to keep orders, stock and payments
consistent when something fails halfway**.

![Catalog of the web app](https://raw.githubusercontent.com/ElcioCestari/order-registration-frontend/main/docs/screenshots/catalogo.png)

## Highlights

* **Modular monolith** (Spring Modulith) whose module boundaries are verified by a test.
* **Idempotent ordering:** repeating `POST /orders` with the same `Idempotency-Key` does not create a second order.
* **No stock left stuck:** exact compensation plus reconciliation routines for expired orders, unanswered payments and
  interrupted reservations.
* **Measured decision:** compensation was raced against MongoDB multi-document transactions with 50 concurrent orders
  ([ADR-0002](docs/adr/0002-compensacao-em-vez-de-transacao.md), in Portuguese). Median time per race:

  | Scenario            | Compensation | Transaction |
  |---------------------|--------------|-------------|
  | 1 product per order | 76 ms        | 142 ms      |
  | 3 products per order| 81 ms        | 683 ms      |

* **Operable:** health probes, structured JSON logs and Prometheus metrics, including business counters.
* **Tested:** integration tests with Testcontainers and Checkstyle on every pull request.

## Architecture

An arrow means "uses the public API of". `shared` (errors and base types) is left out.

```mermaid
graph LR
    payment --> ordering
    payment --> identity
    ordering --> inventory
    ordering --> catalog
    ordering --> identity
    inventory --> catalog
```

## Technologies

* Java 21 / Spring Boot 4.1
* Spring Modulith: a modular monolith whose module boundaries are verified by a test (`ModularityTest`)
* Spring Security with HTTP Basic authentication
* database: **MongoDB**
* cache: **Redis** (the application refuses to start if Redis is not reachable)
* API docs: springdoc-openapi (Swagger UI)
* tests: JUnit 5, Testcontainers (MongoDB and Redis), Checkstyle

## Modules

| Module      | Responsibility                                                                  |
|-------------|---------------------------------------------------------------------------------|
| `identity`  | users, customer sign-up, login and profiles (`ADMIN`, `CUSTOMER`)               |
| `catalog`   | products (`ACTIVE`/`INACTIVE`, sale and cost price) and categories               |
| `inventory` | stock per product and stock reservations (reserve, confirm, release) per order  |
| `ordering`  | orders placed by customers, priced on the server, with stock reserved           |
| `payment`   | one simulated payment per order (`PIX`, `CREDIT_CARD`, `DEBIT_CARD`) that confirms or fails the order |
| `shared`    | exceptions and error handling used by every module                              |

## Endpoints

Every endpoint needs HTTP Basic authentication, except the customer sign-up. Anything not listed below is denied.

| Endpoint                                                         | Who            |
|------------------------------------------------------------------|----------------|
| `POST /users/sign-up`                                            | anyone         |
| `POST /users/login`                                              | any profile    |
| `/users/**`                                                      | ADMIN          |
| `GET /products/**`, `GET /categories/**` (no cost price)         | any profile    |
| `/admin/products/**` (create, edit, activate, deactivate)        | ADMIN          |
| `/admin/inventory/**` (read and set the stock)                   | ADMIN          |
| `POST /orders` (place an order), `GET /orders/**` (own orders)   | CUSTOMER       |
| `GET /admin/orders/**` (every order)                             | ADMIN          |
| `POST /payments` (pay an own order), `GET /payments/{orderId}`   | CUSTOMER       |
| `GET /admin/payments/{orderId}` (any payment)                    | ADMIN          |
| Swagger UI and `/v3/api-docs`                                    | any profile    |
| `GET /actuator/health/**` (health, liveness and readiness)       | anyone         |
| `GET /actuator/metrics`, `GET /actuator/prometheus`              | ADMIN          |

`POST /orders` requires an `Idempotency-Key` header: a new value (a UUID) for each purchase, sent again unchanged
to retry it. Repeating a request with the same key within 24 hours answers the order it already created instead of
placing another; the same key with other items is a 422, and a key whose first request is still running is a 409.

Besides the standard JVM and HTTP metrics, `/actuator/prometheus` counts what the shop does:

| Metric                      | Tag                                                     |
|-----------------------------|---------------------------------------------------------|
| `orders_placed_total`       |                                                         |
| `orders_finished_total`     | `status`: `confirmed`, `payment_failed`, `expired`      |
| `payments_decided_total`    | `result`: `approved`, `rejected`, `expired`             |
| `stock_reservations_total`  | `outcome`: `reserved`, `out_of_stock`                   |
| `reconciliations_total`     | `type`: `unfinished_order`, `unanswered_payment`, `expired_order`, `orphan_reservation`, `interrupted_reservation` |

A counter shows up after its first event and starts over when the application restarts.

The full contract is in the Swagger UI: `http://localhost:8080/swagger-ui.html`.

## How to Run

Requirements: JDK 21 or newer and Docker.

The first ADMIN user is created on startup from `ADMIN_USERNAME` and `ADMIN_PASSWORD`. Copy
[`.env.example`](.env.example) to `.env` and fill them in; Docker Compose reads `.env` automatically.

### Everything with Docker Compose

```bash
docker compose up --build
```

This starts MongoDB, Redis and the API on `http://localhost:8080`.

### API locally, infrastructure in Docker

```bash
docker compose up -d mongodb redis
ADMIN_USERNAME=admin ADMIN_PASSWORD=change-me ./mvnw spring-boot:run
```

### Environment variables

| Variable         | Default                                         | Description                                          |
|------------------|-------------------------------------------------|------------------------------------------------------|
| `MONGODB_URI`    | `mongodb://localhost:27017/order-registration`  | MongoDB connection string                            |
| `REDIS_HOST`     | `localhost`                                     | Redis host                                           |
| `REDIS_PORT`     | `6379`                                          | Redis port                                           |
| `ALLOWED_HOST`   | `http://localhost:4200`                         | CORS allowed origin(s)                               |
| `ADMIN_USERNAME` | (empty)                                         | initial ADMIN, created only if it does not exist yet |
| `ADMIN_PASSWORD` | (empty)                                         | password of the initial ADMIN                        |
| `PAYMENT_SIMULATOR_RESULT` | `APPROVE`                             | answer of every simulated payment: `APPROVE` or `REJECT` |
| `TRACING_SAMPLING` | `1.0`                                         | share of the traces to export, from 0 to 1           |
| `OTLP_TRACES_ENDPOINT` | `http://localhost:4318/v1/traces`     | where to send traces over OTLP/HTTP                  |
| `OTLP_METRICS_ENDPOINT` | `http://localhost:4318/v1/metrics`   | where to send metrics over OTLP/HTTP, every 15s      |
| `OTLP_LOGS_ENDPOINT` | `http://localhost:4318/v1/logs`         | where to send logs over OTLP/HTTP                    |

Logs are JSON on stdout. Those written while serving a request carry its `traceId` and `spanId`.

To see the traces, metrics and logs locally, start the OpenTelemetry Collector and Grafana (LGTM) along with the databases:

```bash
docker compose up -d mongodb redis otel-collector lgtm
```

Then open Grafana at <http://localhost:3000> and go to Explore: traces are in the Tempo data source, metrics in
Prometheus (for example `orders_placed_total`) and logs in Loki (`{service_name="order-registration-api"}`). The
application sends all three to the collector (`observability/otel-collector.yaml`), which forwards them to Grafana.
Logs are still written to stdout, and `/actuator/prometheus` keeps working. Without the collector the application
works the same, and warns in the log that the export failed.

Payments are simulated: there is no real gateway and no card data. The result comes only from
`PAYMENT_SIMULATOR_RESULT`, never from the request, and switching it takes a restart.

Paying writes the payment and then the order, with no transaction between them. A routine runs every minute and
compares each order still waiting for payment with its payment: if the payment was decided over a minute ago, the
order is confirmed or failed as it says; if the gateway has not answered in 5 minutes, the payment is rejected and
the stock goes back.

An order has 15 minutes to be paid (`app.inventory.reservation-ttl`). After that, the same routine expires it:
the order becomes `EXPIRED`, its stock goes back, and a later `POST /payments` answers 409. If the customer pays
at the very moment the window closes, the first one to record the order's payment wins: either the payment goes
through or the order expires, never both.

Placing an order has the same kind of gap: the stock is reserved before the order is saved. A second routine,
every minute, releases reservations still held 15 minutes after reserving whose order was never saved. If the
request left its `Idempotency-Key` behind, the routine takes it over first (it waits while a request still holds
it) and deletes it afterwards, so repeating the request places a new order instead of resuming one with no stock.

Each stock document records which orders hold its reserved units (`holds`). Holding, giving back and consuming
filter on that record, so each one moves the stock at most once per order, and the units of an order can be given
back exactly even when the reservation stopped part way through. On start, the application records the holds of
reservations made before this record existed.

A third routine, every minute, handles a reservation that stopped while its items were being held: one still in
progress 5 minutes after it started. It gives back whatever that order holds and deletes the reservation, so
repeating the request reserves the stock again instead of answering 409 for ever. A request that was only slow
sees the routine took over, gives back what it held and answers 409.

The times are under `app.payment.reconciliation`, `app.ordering.reconciliation` and
`app.inventory.interrupted-reservations` in `application.yml`; the tests turn the schedule off
(`app.scheduling.enabled=false`) and run the routines directly.

## Build and Tests

```bash
./mvnw clean verify
```

Runs the tests and Checkstyle. Most tests start MongoDB and Redis with Testcontainers, so Docker must be running;
without it only the unit tests pass. To build without tests: `./mvnw clean package -DskipTests`.

### HTTP requests

[`http/`](http) has requests for IntelliJ's HTTP Client that exercise a running API, each one checking its own
result. The variables live in `http/http-client.env.json`; the admin credentials go in
`http/http-client.private.env.json` (git-ignored), with `adminUser` and `adminPassword`. To run them without the
IDE, using the JetBrains HTTP Client CLI in Docker:

```bash
./http/run.sh                 # orders.http
./http/run.sh payments.http   # needs the simulator approving (the default)
```

If you wanna talk about something send me an email **elciotaira@gmail.com** with the subject **ORDER-REGISTRATION-API**

## License

Copyright (C) 2021-2026 Elcio Cestari Taira

This project is licensed under the [GNU Affero General Public License v3.0](LICENSE) (`AGPL-3.0-only`).
