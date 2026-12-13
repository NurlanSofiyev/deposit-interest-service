package org.ikigaidigital;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
 import java.util.Map;

public class TimeDepositCalculator {

    private static final Map<String, InterestRule> RULES_BY_PLAN_TYPE = Map.of(
            "basic", new AnnualRateInterestRule(0.01, age -> age > 30),
            "student", new AnnualRateInterestRule(0.03, age -> age > 30 && age < 366),
            "premium", new AnnualRateInterestRule(0.05, age -> age > 45));

    public void updateBalance(List<TimeDeposit> xs, LocalDate asOfDate) {
        for (TimeDeposit deposit : xs) {
            long ageInDays = ChronoUnit.DAYS.between(deposit.getOpenedDate(), asOfDate);
            double interest = RULES_BY_PLAN_TYPE.getOrDefault(deposit.getPlanType(), InterestRule.NO_INTEREST)
                    .monthlyInterest(deposit, ageInDays);

            deposit.setBalance(deposit.getBalance() + roundToCents(interest));
            if (interest > 0) {
                deposit.setLastInterestAppliedDate(asOfDate);
            }
        }
    }

    // new BigDecimal(double) rounds the exact binary value, e.g. 0.015 is 0.01499... and rounds down to 0.01.
    // BigDecimal.valueOf or Math.round would round it up and change production results.
    private static double roundToCents(double interest) {
        return new BigDecimal(interest).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
