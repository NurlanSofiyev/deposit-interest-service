package org.ikigaidigital;

import java.util.function.LongPredicate;

/**
 * Pays one twelfth of a fixed annual rate while the deposit's age is accepted by the plan.
 */
public final class AnnualRateInterestRule implements InterestRule {

    private static final int MONTHS_PER_YEAR = 12;

    private final double annualRate;
    private final LongPredicate paysAtAge;

    public AnnualRateInterestRule(double annualRate, LongPredicate paysAtAge) {
        this.annualRate = annualRate;
        this.paysAtAge = paysAtAge;
    }

    @Override
    public double monthlyInterest(TimeDeposit deposit, long ageInDays) {
        if (!paysAtAge.test(ageInDays)) {
            return 0;
        }
        // Keep this exact order of operations: balance * (rate / 12) gives different doubles and different cents.
        return deposit.getBalance() * annualRate / MONTHS_PER_YEAR;
    }
}
