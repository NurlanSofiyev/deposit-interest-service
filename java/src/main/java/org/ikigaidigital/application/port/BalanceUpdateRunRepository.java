package org.ikigaidigital.application.port;

import org.ikigaidigital.application.BalanceUpdateRun;
import org.ikigaidigital.application.NewBalanceUpdateRun;

import java.util.Optional;

public interface BalanceUpdateRunRepository {

    /**
     * Records the run unless a run with the same idempotency key already exists.
     *
     * @return the recorded run, or empty when the key was already used
     */
    Optional<BalanceUpdateRun> insertIfKeyIsNew(NewBalanceUpdateRun run);

    Optional<BalanceUpdateRun> findByIdempotencyKey(String idempotencyKey);
}
