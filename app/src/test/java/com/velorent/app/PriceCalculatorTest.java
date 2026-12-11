package com.velorent.app;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PriceCalculatorTest {

    @Test
    public void dailyPricingIncludesMinimumOneDayAndGst() {
        long oneDay = PriceCalculator.computeDays(0L, 12L * 60 * 60 * 1000);
        assertEquals(1L, oneDay);

        long threeDays = PriceCalculator.computeDays(0L, 3L * 24 * 60 * 60 * 1000);
        assertEquals(3L, threeDays);

        double base = PriceCalculator.computeBase(true, 1000.0, 200.0, threeDays, 4);
        assertEquals(3000.0, base, 0.001);
        assertEquals(540.0, PriceCalculator.computeTax(base), 0.001);
        assertEquals(3540.0, PriceCalculator.computeTotal(base), 0.001);
    }

    @Test
    public void hourlyPricingUsesHoursAndGst() {
        double base = PriceCalculator.computeBase(false, 1000.0, 250.0, 1L, 5);
        assertEquals(1250.0, base, 0.001);
        assertEquals(225.0, PriceCalculator.computeTax(base), 0.001);
        assertEquals(1475.0, PriceCalculator.computeTotal(base), 0.001);
    }
}
