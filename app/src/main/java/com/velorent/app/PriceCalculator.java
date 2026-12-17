package com.velorent.app;

import java.util.Locale;

/**
 * Pure pricing, schedule, booking-mode, and ID proof validation utilities.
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

    public static double computeTotalWithDeposit(double base, double securityDeposit) {
        return computeTotal(base) + Math.max(0.0, securityDeposit);
    }

    public static boolean isBookingTypeAllowed(String allowedBookingType, boolean isDailyMode) {
        if ("daily".equalsIgnoreCase(allowedBookingType)) return isDailyMode;
        if ("hourly".equalsIgnoreCase(allowedBookingType)) return !isDailyMode;
        return true;
    }

    public static boolean isWithinSchedule(long pickupMs, long dropoffMs, long availFromMs, long availToMs) {
        if (dropoffMs <= pickupMs) return false;
        if (availFromMs > 0L && availToMs > 0L) {
            return pickupMs >= availFromMs && dropoffMs <= availToMs;
        }
        return true;
    }

    public static String normalizeIdProofCode(String labelOrCode) {
        if (labelOrCode == null) return "DL";
        String s = labelOrCode.trim().toLowerCase(Locale.ROOT);
        if (s.contains("aadhaar") || s.contains("aadhar")) return "Aadhaar";
        if (s.contains("pan")) return "PAN";
        return "DL";
    }

    public static boolean isValidIdProof(String labelOrCode, String rawNumber) {
        if (rawNumber == null) return false;
        String clean = rawNumber.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        String code = normalizeIdProofCode(labelOrCode);
        if ("Aadhaar".equals(code)) {
            return clean.matches("^\\d{12}$");
        }
        if ("PAN".equals(code)) {
            return clean.matches("^[A-Z]{5}[0-9]{4}[A-Z]$");
        }
        return clean.matches("^(?=.*[A-Z])(?=.*\\d)[A-Z0-9]{8,20}$");
    }
}
