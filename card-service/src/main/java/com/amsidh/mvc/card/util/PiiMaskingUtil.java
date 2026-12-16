package com.amsidh.mvc.card.util;

import lombok.experimental.UtilityClass;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Utility methods for full and partial PII masking in logs/DTOs and SHA-256 hashing
 * of card numbers and 4-digit PINs.
 */
@UtilityClass
public class PiiMaskingUtil {

    public static String fullMask(String secret) {
        return secret == null ? null : "***MASKED***";
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***MASKED***";
        }
        int at = email.indexOf('@');
        String prefix = at <= 2 ? "*" : email.substring(0, 2) + "***";
        return prefix + email.substring(at);
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) {
            return "***MASKED***";
        }
        return "*".repeat(Math.max(2, phone.length() - 4)) + phone.substring(phone.length() - 4);
    }

    public static String maskAccountOrCard(String value) {
        if (value == null || value.length() <= 4) {
            return "****";
        }
        return "*".repeat(value.length() - 4) + value.substring(value.length() - 4);
    }

    public static String sha256Hex(String rawValue) {
        if (rawValue == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawValue.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
