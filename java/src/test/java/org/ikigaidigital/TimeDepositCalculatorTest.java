package org.ikigaidigital;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Characterisation tests: they pin what the production calculator does today.
 * Every expected value is a literal taken from the current implementation, never recomputed here.
 */
class TimeDepositCalculatorTest {

    private static final LocalDate OPENED = LocalDate.of(2024, 1, 1);

    private final TimeDepositCalculator calculator = new TimeDepositCalculator();

    @ParameterizedTest(name = "{0} plan, {1} days old: 12000.00 -> {2}")
    @CsvSource({
            "basic,   30, 12000.00, false",
            "basic,   31, 12010.00, true",
            "student, 30, 12000.00, false",
            "student, 31, 12030.00, true",
            "student, 365, 12030.00, true",
            "student, 366, 12000.00, false",
            "premium, 31, 12000.00, false",
            "premium, 45, 12000.00, false",
            "premium, 46, 12050.00, true",
    })
    void appliesOneMonthOfInterestOnlyInsideEachPlansAgeWindow(String planType, int ageInDays,
                                                               double expectedBalance, boolean stamped) {
        TimeDeposit deposit = new TimeDeposit(1, planType, 12000.00, OPENED);
        LocalDate asOf = OPENED.plusDays(ageInDays);

        calculator.updateBalance(List.of(deposit), asOf);

        assertThat(deposit.getBalance()).isEqualTo(expectedBalance);
        assertThat(deposit.getLastInterestAppliedDate()).isEqualTo(stamped ? asOf : null);
    }

    @ParameterizedTest(name = "plan type \"{0}\" earns nothing")
    @CsvSource({"gold", "Basic", "''"})
    void unknownPlanTypesEarnNothing(String planType) {
        TimeDeposit deposit = new TimeDeposit(1, planType, 12000.00, OPENED);

        calculator.updateBalance(List.of(deposit), OPENED.plusDays(100));

        assertThat(deposit.getBalance()).isEqualTo(12000.00);
        assertThat(deposit.getLastInterestAppliedDate()).isNull();
    }

    @Test
    void roundsTheMonthlyInterestHalfUpToCents() {
        // 1234567.00 * 1% / 12 = 1028.8058... -> 1028.81
        TimeDeposit deposit = new TimeDeposit(1, "basic", 1234567.00, LocalDate.of(2024, 1, 1));

        calculator.updateBalance(List.of(deposit), LocalDate.of(2024, 2, 15));

        assertThat(deposit.getBalance()).isEqualTo(1235595.81);
    }

    @ParameterizedTest(name = "{0} plan, {1} -> {2}")
    @CsvSource({
            // The interest is the double 0.014999..., so half-up rounding gives 0.01, not 0.02.
            "basic,   18.00, 18.01",
            // balance * rate / 12 gives 0.015000...01 -> 0.02; balance * (rate / 12) would give 0.01.
            "premium,  3.60,  3.62",
    })
    void keepsTheDoubleArithmeticOfTheOriginalFormula(String planType, double balance, double expectedBalance) {
        TimeDeposit deposit = new TimeDeposit(1, planType, balance, OPENED);

        calculator.updateBalance(List.of(deposit), OPENED.plusDays(46));

        assertThat(deposit.getBalance()).isEqualTo(expectedBalance);
    }

    @Test
    void stampsTheDateWhenInterestIsPositiveEvenIfItRoundsToZero() {
        TimeDeposit deposit = new TimeDeposit(1, "basic", 0.50, OPENED);
        LocalDate asOf = OPENED.plusDays(31);

        calculator.updateBalance(List.of(deposit), asOf);

        assertThat(deposit.getBalance()).isEqualTo(0.50);
        assertThat(deposit.getLastInterestAppliedDate()).isEqualTo(asOf);
    }

    @Test
    void doesNotStampAnEligibleDepositWhoseInterestIsZero() {
        TimeDeposit deposit = new TimeDeposit(1, "basic", 0.00, OPENED);

        calculator.updateBalance(List.of(deposit), OPENED.plusDays(31));

        assertThat(deposit.getBalance()).isEqualTo(0.00);
        assertThat(deposit.getLastInterestAppliedDate()).isNull();
    }

    @Test
    void keepsThePreviousStampWhenNoInterestIsEarned() {
        LocalDate previousStamp = LocalDate.of(2024, 12, 1);
        TimeDeposit deposit = new TimeDeposit(1, "student", 12000.00, OPENED, previousStamp);

        calculator.updateBalance(List.of(deposit), OPENED.plusDays(400));

        assertThat(deposit.getBalance()).isEqualTo(12000.00);
        assertThat(deposit.getLastInterestAppliedDate()).isEqualTo(previousStamp);
    }

    @Test
    void appliesAnotherMonthOnEveryCallBecauseTheLastAppliedDateIsNeverRead() {
        LocalDate asOf = OPENED.plusDays(31);
        TimeDeposit deposit = new TimeDeposit(1, "basic", 12000.00, OPENED, asOf);

        calculator.updateBalance(List.of(deposit), asOf);
        calculator.updateBalance(List.of(deposit), asOf);

        assertThat(deposit.getBalance()).isEqualTo(12020.01);
    }

    @Test
    void calculatesEachDepositInTheListIndependently() {
        TimeDeposit basic = new TimeDeposit(1, "basic", 12000.00, OPENED);
        TimeDeposit premium = new TimeDeposit(2, "premium", 12000.00, OPENED);
        TimeDeposit tooYoung = new TimeDeposit(3, "basic", 12000.00, OPENED.plusDays(20));

        calculator.updateBalance(List.of(basic, premium, tooYoung), OPENED.plusDays(46));

        assertThat(basic.getBalance()).isEqualTo(12010.00);
        assertThat(premium.getBalance()).isEqualTo(12050.00);
        assertThat(tooYoung.getBalance()).isEqualTo(12000.00);
    }
}
