package com.velorent.app;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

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
        assertEquals(4540.0, PriceCalculator.computeTotalWithDeposit(base, 1000.0), 0.001);
    }

    @Test
    public void hourlyPricingUsesHoursAndGst() {
        double base = PriceCalculator.computeBase(false, 1000.0, 250.0, 1L, 5);
        assertEquals(1250.0, base, 0.001);
        assertEquals(225.0, PriceCalculator.computeTax(base), 0.001);
        assertEquals(1475.0, PriceCalculator.computeTotal(base), 0.001);
    }

    @Test
    public void enforcesHostBookingTypeAndScheduleWindow() {
        assertTrue(PriceCalculator.isBookingTypeAllowed("hourly", false));
        assertFalse(PriceCalculator.isBookingTypeAllowed("hourly", true));
        assertTrue(PriceCalculator.isBookingTypeAllowed("daily", true));
        assertFalse(PriceCalculator.isBookingTypeAllowed("daily", false));
        assertTrue(PriceCalculator.isBookingTypeAllowed("both", true));
        assertTrue(PriceCalculator.isBookingTypeAllowed("both", false));

        assertTrue(PriceCalculator.isWithinSchedule(1000L, 5000L, 1000L, 6000L));
        assertFalse(PriceCalculator.isWithinSchedule(900L, 5000L, 1000L, 6000L));
        assertFalse(PriceCalculator.isWithinSchedule(1000L, 7000L, 1000L, 6000L));
        assertTrue(PriceCalculator.isWithinSchedule(1000L, 5000L, 0L, 0L));
    }

    @Test
    public void validatesDlAadhaarAndPanNumbers() {
        assertTrue(PriceCalculator.isValidIdProof("Driving License (DL)", "DL14 20110012345"));
        assertFalse(PriceCalculator.isValidIdProof("DL", "INVALID"));

        assertTrue(PriceCalculator.isValidIdProof("Aadhaar Card", "1234 5678 9012"));
        assertFalse(PriceCalculator.isValidIdProof("Aadhaar", "1234567"));

        assertTrue(PriceCalculator.isValidIdProof("PAN Card", "abcde1234f"));
        assertFalse(PriceCalculator.isValidIdProof("PAN", "ABC12345F"));
    }
}
