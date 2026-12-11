package com.velorent.app;

/**
 * Pure pricing calculation utility used by BookingActivity and unit tests.
 */
public final class PriceCalculator {

    public static final double GST_RATE = 0.18;

    private PriceCalculator() {}

    public static long computeDays(long pickupMillis, long dropoffMillis) {
        long diffMs = Math.max(0L, dropoffMillis - pickupMillis);
        long days = diffMs / (1000L * 60L * 60L * 24L);
        return Math.max(1L, days);
    }

    public static double computeBase(boolean isDaily, double pricePerDay, double pricePerHour, long days, int hours) {
        if (isDaily) {
            return Math.max(1L, days) * Math.max(0.0, pricePerDay);
        }
        return Math.max(1, hours) * Math.max(0.0, pricePerHour);
    }

    public static double computeTax(double base) {
        return Math.round(base * GST_RATE);
    }

    public static double computeTotal(double base) {
        return base + computeTax(base);
    }
}
