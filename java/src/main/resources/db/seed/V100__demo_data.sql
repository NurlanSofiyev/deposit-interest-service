-- Demo data for running the service locally; tests do not load it.
-- Ages depend on the as-of date you pass to the update endpoint, e.g. date=2024-03-01:
--   1 basic   (60 days)  earns 1%     4 premium (121 days) earns 5%
--   2 student (15 days)  too young     5 student (639 days) past its first year
--   3 premium (36 days)  waits to 45   6 gold               unknown plan, never earns
INSERT INTO "timeDeposits" ("id", "planType", "openedDate", "lastInterestAppliedDate", "balance") VALUES
    (1, 'basic',   DATE '2024-01-01', NULL, 12000.00),
    (2, 'student', DATE '2024-02-15', NULL, 12000.00),
    (3, 'premium', DATE '2024-01-25', NULL, 24000.00),
    (4, 'premium', DATE '2023-11-01', NULL, 24000.00),
    (5, 'student', DATE '2022-06-01', NULL, 12000.00),
    (6, 'gold',    DATE '2023-01-01', NULL, 12000.00);

INSERT INTO "withdrawals" ("id", "timeDepositId", "amount", "date") VALUES
    (1, 1, 500.00,  DATE '2024-01-20'),
    (2, 1, 250.00,  DATE '2024-02-10'),
    (3, 4, 1000.00, DATE '2024-01-05');
