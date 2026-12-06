package com.sep.bankservice.utils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CardValidator {

    private static final Pattern EXPIRY_FORMAT = Pattern.compile("^(0[1-9]|1[0-2])/(\\d{2})$");

    private CardValidator() {
    }

    public static boolean isValidPan(String pan) {
        if (pan == null || !pan.matches("\\d{13,19}")) {
            return false;
        }
        int sum = 0;
        boolean doubleDigit = false;
        for (int i = pan.length() - 1; i >= 0; i--) {
            int digit = pan.charAt(i) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    public static Optional<LocalDate> parseExpiry(String value) {
        if (value == null) {
            return Optional.empty();
        }
        Matcher matcher = EXPIRY_FORMAT.matcher(value.trim());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        int month = Integer.parseInt(matcher.group(1));
        int year = 2000 + Integer.parseInt(matcher.group(2));
        return Optional.of(YearMonth.of(year, month).atEndOfMonth());
    }

    public static boolean isExpired(LocalDate expiryDate) {
        return expiryDate.isBefore(LocalDate.now(ZoneOffset.UTC));
    }
}