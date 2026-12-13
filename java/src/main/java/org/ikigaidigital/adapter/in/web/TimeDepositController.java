package org.ikigaidigital.adapter.in.web;

import org.ikigaidigital.Money;
import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.Withdrawal;
import org.ikigaidigital.adapter.in.web.api.TimeDepositsApi;
import org.ikigaidigital.adapter.in.web.api.model.BalanceUpdateRunDto;
import org.ikigaidigital.adapter.in.web.api.model.TimeDepositDto;
import org.ikigaidigital.adapter.in.web.api.model.WithdrawalDto;
import org.ikigaidigital.application.BalanceUpdateResult;
import org.ikigaidigital.application.BalanceUpdateRun;
import org.ikigaidigital.application.BalanceUpdateService;
import org.ikigaidigital.application.TimeDepositQueryService;
import org.ikigaidigital.application.TimeDepositWithWithdrawals;
import org.ikigaidigital.application.UpdateBalancesCommand;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@RestController
class TimeDepositController implements TimeDepositsApi {

    private static final String IDEMPOTENT_REPLAYED_HEADER = "Idempotent-Replayed";

    private final TimeDepositQueryService queryService;
    private final BalanceUpdateService balanceUpdateService;

    TimeDepositController(TimeDepositQueryService queryService, BalanceUpdateService balanceUpdateService) {
        this.queryService = queryService;
        this.balanceUpdateService = balanceUpdateService;
    }

    @Override
    public ResponseEntity<List<TimeDepositDto>> getTimeDeposits() {
        return ResponseEntity.ok(queryService.findAll().stream().map(TimeDepositController::toDto).toList());
    }

    @Override
    public ResponseEntity<BalanceUpdateRunDto> updateBalances(String idempotencyKey, LocalDate date) {
        BalanceUpdateResult result = balanceUpdateService.updateBalances(
                new UpdateBalancesCommand(idempotencyKey, date, CorrelationIdFilter.currentCorrelationId()));
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (result.replayed()) {
            response.header(IDEMPOTENT_REPLAYED_HEADER, "true");
        }
        return response.body(toDto(result.run()));
    }

    private static TimeDepositDto toDto(TimeDepositWithWithdrawals item) {
        TimeDeposit deposit = item.deposit();
        return new TimeDepositDto()
                .id(deposit.getId())
                .planType(deposit.getPlanType())
                .balance(Money.toTwoDecimals(deposit.getBalance()))
                .openedDate(deposit.getOpenedDate())
                .lastInterestAppliedDate(deposit.getLastInterestAppliedDate())
                .withdrawals(item.withdrawals().stream().map(TimeDepositController::toDto).toList());
    }

    private static BalanceUpdateRunDto toDto(BalanceUpdateRun run) {
        return new BalanceUpdateRunDto()
                .runId(run.id())
                .idempotencyKey(run.idempotencyKey())
                .asOfDate(run.asOfDate())
                .depositsProcessed(run.depositsProcessed())
                .executedAt(run.executedAt().atOffset(ZoneOffset.UTC));
    }

    private static WithdrawalDto toDto(Withdrawal withdrawal) {
        return new WithdrawalDto().id(withdrawal.id()).amount(withdrawal.amount()).date(withdrawal.date());
    }
}
