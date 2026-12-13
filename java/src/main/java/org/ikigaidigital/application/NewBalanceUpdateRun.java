package org.ikigaidigital.application;

import java.time.Instant;
import java.time.LocalDate;

public record NewBalanceUpdateRun(String idempotencyKey, LocalDate requestedAsOfDate, LocalDate asOfDate,
                                  int depositsProcessed, String correlationId, Instant executedAt) {
}
