package org.ikigaidigital.application;

import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.TimeDepositCalculator;
import org.ikigaidigital.application.port.BalanceUpdateRunRepository;
import org.ikigaidigital.application.port.TimeDepositRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class BalanceUpdateService {

    private static final Logger log = LoggerFactory.getLogger(BalanceUpdateService.class);

    private final TimeDepositRepository timeDeposits;
    private final BalanceUpdateRunRepository runs;
    private final TimeDepositCalculator calculator;
    private final Clock clock;

    public BalanceUpdateService(TimeDepositRepository timeDeposits, BalanceUpdateRunRepository runs,
                                TimeDepositCalculator calculator, Clock clock) {
        this.timeDeposits = timeDeposits;
        this.runs = runs;
        this.calculator = calculator;
        this.clock = clock;
    }

    /**
     * Applies one month of interest to every deposit, once per idempotency key. Everything happens in one
     * transaction: if anything fails, no balance changes and the key stays unused, so the caller can retry.
     */
    @Transactional
    public BalanceUpdateResult updateBalances(UpdateBalancesCommand command) {
        LocalDate asOfDate = Objects.requireNonNullElseGet(command.requestedAsOfDate(), () -> LocalDate.now(clock));

        // Locking every deposit first makes concurrent runs execute one after another, each on the balances the
        // previous one committed, so no update is lost.
        List<TimeDeposit> deposits = timeDeposits.findAllForUpdate();

        Optional<BalanceUpdateRun> recorded = runs.insertIfKeyIsNew(new NewBalanceUpdateRun(
                command.idempotencyKey(), command.requestedAsOfDate(), asOfDate, deposits.size(),
                command.correlationId(), clock.instant()));
        if (recorded.isEmpty()) {
            return replay(command);
        }

        calculator.updateBalance(deposits, asOfDate);
        timeDeposits.saveBalances(deposits);
        log.info("Run {} applied interest as of {} to {} deposits", recorded.get().id(), asOfDate, deposits.size());
        return new BalanceUpdateResult(recorded.get(), false);
    }

    private BalanceUpdateResult replay(UpdateBalancesCommand command) {
        BalanceUpdateRun original = runs.findByIdempotencyKey(command.idempotencyKey()).orElseThrow();
        if (!Objects.equals(original.requestedAsOfDate(), command.requestedAsOfDate())) {
            throw new IdempotencyKeyReusedException(command.idempotencyKey());
        }
        log.info("Idempotency key already used by run {}; returning it without applying interest again",
                original.id());
        return new BalanceUpdateResult(original, true);
    }
}
