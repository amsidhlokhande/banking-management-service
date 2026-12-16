package com.amsidh.mvc.gateway.util;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

import java.util.regex.Pattern;

/**
 * Logback converter enforcing full and partial PII masking across all gateway logs.
 */
public class PiiMaskingLogConverter extends MessageConverter {

    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|passcode|secret|token|accessToken|refreshToken|authorization|apiKey|privateKey|cvv|pin)\"?\\s*[:=]\\s*\"?)([^\",\\s}]+)(\"?)"
    );
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "([a-zA-Z0-9._%+-]{2})[a-zA-Z0-9._%+-]*(@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})"
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(\\+\\d{1,3}|\\b)\\d{6}(\\d{4})\\b"
    );
    private static final Pattern ACCOUNT_OR_AADHAAR_PATTERN = Pattern.compile(
            "\\b(\\d{4})\\d{4,8}(\\d{4})\\b"
    );

    @Override
    public String convert(ILoggingEvent event) {
        return maskMessage(super.convert(event));
    }

    public static String maskMessage(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        String masked = SECRET_PATTERN.matcher(message).replaceAll("$1***MASKED***$3");
        masked = EMAIL_PATTERN.matcher(masked).replaceAll("$1***$2");
        masked = PHONE_PATTERN.matcher(masked).replaceAll("$1******$2");
        masked = ACCOUNT_OR_AADHAAR_PATTERN.matcher(masked).replaceAll("$1********$2");
        return masked;
    }
}
