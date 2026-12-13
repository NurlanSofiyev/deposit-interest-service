package org.ikigaidigital;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The calculator keeps balances as doubles; everything stored or shown uses two-decimal amounts.
 */
public final class Money {

    private Money() {
    }

    public static BigDecimal toTwoDecimals(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }
}
