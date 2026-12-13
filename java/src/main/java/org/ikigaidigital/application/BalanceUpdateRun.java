package org.ikigaidigital.application;

import java.time.Instant;
import java.time.LocalDate;

public record BalanceUpdateRun(int id, String idempotencyKey, LocalDate requestedAsOfDate, LocalDate asOfDate,
                               int depositsProcessed, String correlationId, Instant executedAt) {
}
