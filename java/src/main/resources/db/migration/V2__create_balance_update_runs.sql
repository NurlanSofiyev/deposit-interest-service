-- One row per run of the balance update: the idempotency record and the run-level audit trail.
CREATE TABLE "balanceUpdateRuns" (
    "id"                INTEGER      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    "idempotencyKey"    VARCHAR(255) NOT NULL UNIQUE,
    -- The date the caller sent (NULL = "today"). Retries are matched on this, not on the resolved date, so a
    -- retry without a date that arrives after midnight is still recognised as the same request.
    "requestedAsOfDate" DATE,
    "asOfDate"          DATE         NOT NULL,
    "depositsProcessed" INTEGER      NOT NULL,
    "correlationId"     VARCHAR(64)  NOT NULL,
    "executedAt"        TIMESTAMPTZ  NOT NULL
);
