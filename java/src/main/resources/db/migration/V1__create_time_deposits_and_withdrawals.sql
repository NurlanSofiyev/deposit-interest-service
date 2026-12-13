-- Table and column names follow the brief exactly, so the camelCase identifiers are quoted.
CREATE TABLE "timeDeposits" (
    "id"                      INTEGER        PRIMARY KEY,
    "planType"                VARCHAR(50)    NOT NULL,
    "openedDate"              DATE           NOT NULL,
    "lastInterestAppliedDate" DATE,
    "balance"                 NUMERIC(19, 2) NOT NULL
);

CREATE TABLE "withdrawals" (
    "id"            INTEGER        PRIMARY KEY,
    "timeDepositId" INTEGER        NOT NULL REFERENCES "timeDeposits" ("id"),
    "amount"        NUMERIC(19, 2) NOT NULL,
    "date"          DATE           NOT NULL
);

-- Postgres does not index foreign keys automatically.
CREATE INDEX "withdrawals_timeDepositId_idx" ON "withdrawals" ("timeDepositId");
