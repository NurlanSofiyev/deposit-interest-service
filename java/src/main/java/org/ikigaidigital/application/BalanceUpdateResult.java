package org.ikigaidigital.application;

/**
 * @param replayed {@code true} when the idempotency key had already been used and nothing was applied again
 */
public record BalanceUpdateResult(BalanceUpdateRun run, boolean replayed) {
}
