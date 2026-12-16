package com.amsidh.mvc.account.util;

import lombok.experimental.UtilityClass;

/**
 * Full and partial PII masking utilities applied prior to structured logging or audit persistence.
 */
@UtilityClass
public class PiiMaskingUtil {

    private static final String MASKED = "***MASKED***";

    public static String fullMask(String secret) {
        return secret == null ? null : MASKED;
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return MASKED;
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return MASKED;
        }
        String prefix = at <= 2 ? "*" : email.substring(0, 2) + "***";
        return prefix + email.substring(at);
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) {
            return MASKED;
        }
        int visibleDigits = 4;
        if (phone.startsWith("+") && phone.length() >= 7) {
            String countryPrefix = phone.substring(0, 3);
            String maskedMid = "*".repeat(phone.length() - 3 - visibleDigits);
            return countryPrefix + maskedMid + phone.substring(phone.length() - visibleDigits);
        }
        return "*".repeat(Math.max(2, phone.length() - visibleDigits))
                + phone.substring(phone.length() - visibleDigits);
    }

    public static String maskAccountOrCard(String value) {
        if (value == null || value.length() <= 4) {
            return "****";
        }
        return "*".repeat(value.length() - 4) + value.substring(value.length() - 4);
    }

    public static String maskPan(String pan) {
        if (pan == null || pan.length() != 10) {
            return MASKED;
        }
        return pan.substring(0, 2) + "*****" + pan.substring(7);
    }

    public static String maskAadhaar(String aadhaar) {
        if (aadhaar == null) {
            return MASKED;
        }
        String digitsOnly = aadhaar.replaceAll("[\\s-]", "");
        if (digitsOnly.length() != 12) {
            return MASKED;
        }
        return "********" + digitsOnly.substring(8);
    }
}
