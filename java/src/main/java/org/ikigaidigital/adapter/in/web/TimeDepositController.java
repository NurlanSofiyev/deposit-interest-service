package org.ikigaidigital.adapter.in.web;

import org.ikigaidigital.Money;
import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.Withdrawal;
import org.ikigaidigital.adapter.in.web.api.TimeDepositsApi;
import org.ikigaidigital.adapter.in.web.api.model.BalanceUpdateRunDto;
import org.ikigaidigital.adapter.in.web.api.model.TimeDepositDto;
import org.ikigaidigital.adapter.in.web.api.model.WithdrawalDto;
import org.ikigaidigital.application.TimeDepositQueryService;
import org.ikigaidigital.application.TimeDepositWithWithdrawals;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
class TimeDepositController implements TimeDepositsApi {

    private final TimeDepositQueryService queryService;

    TimeDepositController(TimeDepositQueryService queryService) {
        this.queryService = queryService;
    }

    @Override
    public ResponseEntity<List<TimeDepositDto>> getTimeDeposits() {
        return ResponseEntity.ok(queryService.findAll().stream().map(TimeDepositController::toDto).toList());
    }

    @Override
    public ResponseEntity<BalanceUpdateRunDto> updateBalances(String idempotencyKey, LocalDate date) {
        throw new UnsupportedOperationException("Not implemented yet");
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

    private static WithdrawalDto toDto(Withdrawal withdrawal) {
        return new WithdrawalDto().id(withdrawal.id()).amount(withdrawal.amount()).date(withdrawal.date());
    }
}
