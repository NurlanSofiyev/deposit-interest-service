# Assumptions

Each entry: what was unclear, what I assumed, and why.

## The calculator

- **Changing `TimeDeposit` and `updateBalance`.** The brief no longer says whether they may change. I kept both
  public APIs exactly as they were (same class, package, constructors and method signature) and only restructured the
  calculator's internals, because they are shared production code and "keep its behaviour unchanged" is the one firm
  rule.
- **Money as `double`.** The calculator works in `double` and rounds with `new BigDecimal(double)`. I kept that
  arithmetic exactly, because any "cleaner" version changes results (basic 18.00 → 18.01 today, 18.02 with
  `BigDecimal` arithmetic). Amounts are converted to two decimals only at the edges: the database and the JSON.
- **Repeated runs.** The code adds one month of interest on every call and never reads `lastInterestAppliedDate`.
  I kept that: every run with a **new** idempotency key pays another month, whatever the date. Deciding that interest
  is paid once per period is a business rule the brief does not give.
- **`lastInterestAppliedDate`** keeps the calculator's semantics: it is set when the unrounded interest is above
  zero (even if it rounds to 0.00) and is never cleared; a run with an earlier date overwrites a later one.
- **Plan types** are case-sensitive, as in the code: `Basic` is an unknown plan and earns nothing.
- **Java** is the reference implementation, so I built the solution in Java and removed the other starters.

## The API

- **Paths and methods.** The brief names the operations, not the paths. I used `GET /time-deposits` and
  `POST /time-deposits/balance-updates`. The update is a `POST` because repeating it changes the result.
- **Mandatory `Idempotency-Key`.** The brief only mentions an optional date. I made the header mandatory because
  the endpoint moves money and is meant to be called by a scheduler that retries after timeouts; without the key a
  lost response plus a retry would pay interest twice. A missing key returns `400`. The key is stored in the same
  transaction as the balances, so a failed run leaves it unused.
- **Matching a retry.** A retry is the same key with the same *requested* date. "No date" is compared as "no date",
  not as the date it resolved to, so a retry that arrives after midnight is still recognised. The same key with a
  different date returns `422`.
- **Idempotency keys are global**, because there is a single caller. With several clients they would be scoped per
  client.
- **Update response.** The brief does not define it. The `POST` returns a summary of the run (`runId`,
  `idempotencyKey`, `asOfDate`, `depositsProcessed`, `executedAt`), which a replay can return unchanged; the new
  balances are read with `GET`.
- **"Today"** is today in the server's time zone (the JVM default). In production I would pin the bank's business
  time zone in configuration.
- **Dates** are ISO 8601 (`2024-03-01`) in the query string and the JSON; amounts are JSON numbers with two
  decimals.
- **Correlation id.** A caller-supplied `X-Correlation-Id` is used if it is short and plain (letters, digits,
  `.`, `_`, `-`, up to 64 characters); otherwise one is generated. It is echoed, logged and stored with the run.
- **No paging.** The brief asks for all deposits, so `GET` returns all of them. At a large scale it would need
  paging.
- **No authentication.** The brief does not mention it. In production only the scheduler should be allowed to call
  the update endpoint (gateway or service role).

## Data

- **Withdrawals** have no effect on balances or interest: the calculator never reads them. They are only returned
  by `GET`, nested under their deposit.
- **Out of scope**, because the brief allows exactly two endpoints and seeding is not an endpoint: creating
  deposits or accounts, paying money in, creating or changing withdrawals, and updating a single deposit.
- **Table and column names** follow the brief exactly (`timeDeposits`, `planType`, …), so they are quoted
  identifiers in PostgreSQL. Ids are plain integers given by the seed data, since nothing creates deposits.
- **Amounts** are `NUMERIC(19,2)` in a single currency.
- **A third table**, `balanceUpdateRuns`, is added beyond the two in the brief: one row per run, used for
  idempotency and as the run-level audit trail. The two specified tables are exactly as listed.
- **Seed data** lives in its own Flyway location (`db/seed`), separate from the schema, so it could be left out of a
  production deployment. Tests do not use it; each test inserts its own rows.

## Load, concurrency and audit

- **Load and data volume.** The brief gives no performance requirements. I assumed the update endpoint is called
  by a scheduler a few times a day at most, far below one request per second, and that there are thousands to low
  hundreds of thousands of deposits. So all deposits are processed in one transaction that locks them
  (`SELECT … FOR UPDATE`): the simplest model that is atomic and safe under concurrent calls. Its cost grows with the
  **number of deposits**, not with the call rate. If a run starts taking more than a few seconds, the next step is
  processing in batches, each in its own transaction, with a per-deposit "already paid in this run" marker so a
  resumed run cannot pay twice.
- **Database and isolation.** PostgreSQL at its default READ COMMITTED. The row lock prevents lost updates, so a
  stricter level would only add failed transactions and retries. The replay check relies on READ COMMITTED: under
  REPEATABLE READ a conflicting key insert raises a serialization error instead.
- **Single writer.** Correctness assumes every balance change goes through this service. A manual script that
  reads, calculates and writes back without locking could still lose an update.
- **Audit trail.** The brief does not mention auditing. I assumed a run-level audit is enough for this exercise:
  `balanceUpdateRuns` records every run's as-of date, idempotency key, correlation id, number of deposits processed
  and time. I did not build a per-deposit interest ledger (balance before, interest and balance after for each run).
  A bank needs one for reconciliation and for reversing a wrong run, but what to record, how long to keep it and how
  reversals work are business decisions; I would rather design it with them than invent a half-ledger. It is the
  natural next step.
