package com.amsidh.mvc.loan.util;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

import java.util.regex.Pattern;

/**
 * Logback MessageConverter applying full and partial PII masking to all log messages.
 */
public class PiiMaskingMessageConverter extends MessageConverter {

    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|passcode|secret|token|accessToken|refreshToken|authorization|apiKey|privateKey|cvv|pin)\"?\\s*[:=]\\s*\"?)([^\",\\s}]+)(\"?)"
    );
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "([a-zA-Z0-9._%+-]{2})[a-zA-Z0-9._%+-]*(@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})"
    );
    private static final Pattern ACCOUNT_CARD_PATTERN = Pattern.compile(
            "(?<![+\\d])(\\d{4})\\d{4,8}(\\d{4})(?!\\d)"
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?<!\\d)(\\+?\\d{1,3})?\\d{6}(\\d{4})(?!\\d)"
    );

    @Override
    public String convert(ILoggingEvent event) {
        String message = super.convert(event);
        return maskMessage(message);
    }

    public static String maskMessage(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        String result = SECRET_PATTERN.matcher(message).replaceAll("$1***MASKED***$3");
        result = EMAIL_PATTERN.matcher(result).replaceAll("$1***$2");
        result = ACCOUNT_CARD_PATTERN.matcher(result).replaceAll("$1********$2");
        result = PHONE_PATTERN.matcher(result).replaceAll("$1******$2");
        return result;
    }
}
