package com.amsidh.mvc.keymanager.util;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

import java.util.regex.Pattern;

public class PiiMaskingLogConverter extends MessageConverter {

    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|passcode|secret|client_secret|refresh_token|access_token|token|accessToken|refreshToken|authorization|apiKey|privateKey)\"?\\s*[:=]\\s*\"?)([^\",\\s}]+)(\"?)"
    );
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "([a-zA-Z0-9._%+-]{2})[a-zA-Z0-9._%+-]*(@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})"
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
        return EMAIL_PATTERN.matcher(masked).replaceAll("$1***$2");
    }
}
