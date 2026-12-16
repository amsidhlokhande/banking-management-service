package com.amsidh.mvc.card.config;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

import java.util.regex.Pattern;

/**
 * Logback message converter enforcing full secret/PIN/CVV masking and partial PII masking
 * for emails, phone numbers, and card/account numbers across text and JSON appenders.
 */
public class PiiMaskingMessageConverter extends MessageConverter {

    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|passcode|secret|token|accessToken|refreshToken|authorization|apiKey|privateKey|cvv|pin)\"?\\s*[:=]\\s*\"?)([^\",\\s}]+)(\"?)"
    );
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "([a-zA-Z0-9._%+-]{2})[a-zA-Z0-9._%+-]*(@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})"
    );
    private static final Pattern INTL_PHONE_PATTERN = Pattern.compile(
            "(?<!\\d)(\\+\\d{1,3})\\d{6}(\\d{4})(?!\\d)"
    );
    private static final Pattern CARD_OR_ACCOUNT_PATTERN = Pattern.compile(
            "(?<![\\d+])(\\d{4})\\d{4,8}(\\d{4})(?!\\d)"
    );
    private static final Pattern LOCAL_PHONE_PATTERN = Pattern.compile(
            "(?<![\\d+])\\d{6}(\\d{4})(?!\\d)"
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
        String masked = SECRET_PATTERN.matcher(message).replaceAll("$1***MASKED***$3");
        masked = EMAIL_PATTERN.matcher(masked).replaceAll("$1***$2");
        masked = INTL_PHONE_PATTERN.matcher(masked).replaceAll("$1******$2");
        masked = CARD_OR_ACCOUNT_PATTERN.matcher(masked).replaceAll("$1********$2");
        masked = LOCAL_PHONE_PATTERN.matcher(masked).replaceAll("******$1");
        return masked;
    }
}
