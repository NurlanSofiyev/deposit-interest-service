# Time Deposit Interest Service

A REST API and a PostgreSQL database built around an existing, production-proven interest calculator for time
deposits. The calculator's results are unchanged; tests with literal expected values prove it.

The original brief and starter code are in this repository's git history.

## Run it

Prerequisites: **JDK 17+** and **Docker** (running).

```bash
cd java
./mvnw spring-boot:run
```

This starts PostgreSQL from `java/compose.yaml`, creates the tables, loads six demo deposits and serves the API on
<http://localhost:8080>. No local Maven installation is needed; `./mvnw` downloads the right version.

Run the tests (Docker needed: the API tests use a real PostgreSQL through Testcontainers):

```bash
cd java
./mvnw test
```

## Try it with Swagger

Open <http://localhost:8080/swagger-ui.html>. It shows the contract
[`time-deposits.yaml`](java/src/main/resources/static/openapi/time-deposits.yaml).

1. **List the deposits.** `GET /time-deposits` → *Try it out* → *Execute*. You get six demo deposits; deposit 1
   has two withdrawals.
2. **Apply one month of interest.** `POST /time-deposits/balance-updates` → *Try it out*:
   - `Idempotency-Key`: keep the example `run-2024-03-01`, or type any new value;
   - `date`: `2024-03-01` (leave it empty to use today);
   - *Execute*. The response describes the run: `runId`, `asOfDate`, `depositsProcessed`, `executedAt`.
3. **See the result.** Run the `GET` again. As of 2024-03-01 only deposit 1 (basic, 60 days old) and deposit 4
   (premium, 121 days old) earn interest: 12,000.00 → **12,010.00** and 24,000.00 → **24,100.00**, both stamped
   `lastInterestAppliedDate: 2024-03-01`. The others are too young, past their plan's window, or on an unknown plan.
4. **Retry safely.** *Execute* the same `POST` again. You get the same body plus the header
   `Idempotent-Replayed: true`, and no balance changes.
5. **Misuse.** The same key with another date returns `422`. No key at all returns `400`. A **new** key pays
   another month, as the calculator defines.

The same with curl:

```bash
curl -s http://localhost:8080/time-deposits
curl -s -X POST -H 'Idempotency-Key: run-2024-03-01' \
  'http://localhost:8080/time-deposits/balance-updates?date=2024-03-01'
```

## Endpoints

| Method and path | What it does |
|---|---|
| `GET /time-deposits` | Every deposit with `id`, `planType`, `balance`, `openedDate`, `lastInterestAppliedDate` and its `withdrawals`. |
| `POST /time-deposits/balance-updates?date=YYYY-MM-DD` | Applies one month of interest to every deposit as of `date` (default: today). Requires `Idempotency-Key`. |

Every response carries `X-Correlation-Id` (the caller's value, or a generated one); it appears in every log line of
the request together with the idempotency key.

## Architecture

Hexagonal: dependencies point inwards, and [`ArchitectureTest`](java/src/test/java/org/ikigaidigital/ArchitectureTest.java)
fails the build if they don't.

```
adapter.in.web ─────────► application ─────────► domain (org.ikigaidigital)
(controller, filter)      (use cases, ports)      (TimeDeposit, TimeDepositCalculator, InterestRule, …)
                               ▲
adapter.out.persistence ───────┘ implements the ports with JDBC
bootstrap: Spring Boot main class and wiring of the framework-free domain
```

- **Domain**: `TimeDeposit` is untouched. `TimeDepositCalculator.updateBalance(List, LocalDate)` keeps its
  signature and behaviour; the plan rules moved out of the if/else chain into one `InterestRule` per plan type, so a
  new plan is one new entry (or one new `InterestRule` for more complex terms) without touching the others.
- **Application**: `TimeDepositQueryService` (read) and `BalanceUpdateService` (write) own the transactions.
- **Contract first**: the controller implements interfaces generated from the OpenAPI file at build time, so the
  code cannot drift from the contract without failing to compile.

How `POST` works, in one transaction:

1. Lock every deposit, ordered by id (`SELECT … FOR UPDATE`).
2. Record the run with its idempotency key (`INSERT … ON CONFLICT DO NOTHING`). If the key exists, return the
   original run (or `422` if it was sent with a different date) and change nothing.
3. Run the unchanged calculator and save the new balances.
4. Commit. On any failure everything rolls back, including the key, so the caller can simply retry.

## Design decisions and trade-offs

| Decision | Why | What it costs | Revisit when |
|---|---|---|---|
| The calculator keeps `double`; amounts become `NUMERIC(19,2)` only when stored or shown | Preserves production results exactly. A `BigDecimal` rewrite changes them: basic 18.00 gives 18.01 today but 18.02 with `BigDecimal` arithmetic. | `double` is not ideal for money | The business accepts a migration with reconciliation |
| One transaction locks all deposits (READ COMMITTED + `FOR UPDATE`) | Atomic; concurrent runs execute one after another on committed balances, so no update is lost; readers never wait | Cost grows with the number of deposits (memory, lock time) | A run takes more than a few seconds: process in batches with a per-deposit "paid in this run" marker |
| Mandatory `Idempotency-Key`, stored with the run in the same transaction | A scheduler that retries after a lost response cannot pay interest twice | Callers must generate keys | Several clients: scope keys per client |
| Run-level audit (`balanceUpdateRuns`) only | Comes free with idempotency; answers "did the run happen, when, with which key" | No per-deposit history | Reconciliation or reversals are needed: add a ledger |
| JDBC (`JdbcClient`) instead of JPA | `FOR UPDATE`, `ON CONFLICT` and the brief's quoted camelCase names stay explicit and reviewable | Some hand-written row mapping | The schema grows large |
| No use-case interfaces in front of the services | One implementation and one driving adapter; an interface would add indirection without benefit | — | A second driving adapter (e.g. a message listener) appears |
| Spring Boot 3.5 | Mature, well-known line chosen for the time box | Not the newest major version | Upgrade to 4.x (mechanical) |

The load assumptions behind these choices are in [ASSUMPTIONS.md](ASSUMPTIONS.md).

## Tests

- [`TimeDepositCalculatorTest`](java/src/test/java/org/ikigaidigital/TimeDepositCalculatorTest.java): 20
  characterisation tests written **before** the refactoring, with literal expected values: every plan's age
  boundaries, unknown plans, the rounding cases that only the original `double` arithmetic produces, the date stamp,
  repeated calls and several deposits at once. Breaking the calculator on purpose in nine different ways (rounding
  method, order of operations, each boundary, stamping, case-insensitive plans, interest carried between deposits)
  makes them fail every time.
- API tests over HTTP against a real PostgreSQL (Testcontainers): the `GET` response shape; the `POST` result and
  stored balances; today's date; idempotent replays, `400` and `422`; a retry without a date after midnight; and two
  concurrency tests. Removing the row lock makes the concurrency test fail (balances end at 12,010.00 instead of
  12,020.01), which shows it really tests the lock.
- [`ArchitectureTest`](java/src/test/java/org/ikigaidigital/ArchitectureTest.java): the dependency rules above.

## Project layout

```
java/
├── compose.yaml                          local PostgreSQL for spring-boot:run
├── src/main/resources/
│   ├── static/openapi/time-deposits.yaml the API contract (source of truth)
│   ├── db/migration/                     schema (Flyway)
│   └── db/seed/                          demo data, kept apart from the schema
└── src/main/java/org/ikigaidigital/
    ├── TimeDeposit, TimeDepositCalculator, InterestRule, AnnualRateInterestRule, Money, Withdrawal
    ├── application/                      use cases and ports
    ├── adapter/in/web/                   controller, correlation-id filter, error handling
    ├── adapter/out/persistence/          JDBC repositories
    └── bootstrap/                        Spring Boot application and wiring
```
