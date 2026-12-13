package org.ikigaidigital;

/**
 * The interest terms of one plan type.
 */
@FunctionalInterface
public interface InterestRule {

    InterestRule NO_INTEREST = (deposit, ageInDays) -> 0;

    /**
     * One month of interest for the deposit at the given age, before rounding; zero when the deposit does not
     * earn interest at that age.
     */
    double monthlyInterest(TimeDeposit deposit, long ageInDays);
}
