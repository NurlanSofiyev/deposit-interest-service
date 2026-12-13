package org.ikigaidigital.application;

import java.time.LocalDate;

/**
 * @param requestedAsOfDate the date the caller sent, or {@code null} for today
 */
public record UpdateBalancesCommand(String idempotencyKey, LocalDate requestedAsOfDate, String correlationId) {
}
