package com.amsidh.mvc.loan.util;

import lombok.experimental.UtilityClass;

/**
 * Utility for full and partial PII masking before logging or returning sensitive values.
 */
@UtilityClass
public class PiiMaskingUtil {

    private static final String FULL_MASK = "***MASKED***";

    public static String fullMask(String secret) {
        return secret == null ? null : FULL_MASK;
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return FULL_MASK;
        }
        int at = email.indexOf('@');
        if (at <= 0 || at == email.length() - 1) {
            return FULL_MASK;
        }
        String prefix = at <= 2 ? "*" : email.substring(0, 2) + "***";
        return prefix + email.substring(at);
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) {
            return FULL_MASK;
        }
        if (phone.length() <= 6) {
            return "*".repeat(phone.length() - 4) + phone.substring(phone.length() - 4);
        }
        int prefixLen = phone.startsWith("+") ? Math.min(3, phone.length() - 4) : 0;
        String prefix = phone.substring(0, prefixLen);
        int maskedLen = Math.max(2, phone.length() - prefixLen - 4);
        return prefix + "*".repeat(maskedLen) + phone.substring(phone.length() - 4);
    }

    public static String maskAccountOrCard(String value) {
        if (value == null || value.length() <= 4) {
            return "****";
        }
        return "*".repeat(value.length() - 4) + value.substring(value.length() - 4);
    }
}
