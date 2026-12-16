package com.amsidh.mvc.gateway.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PiiMaskingLogConverterTest {

    @Test
    void shouldMaskSecretsEmailsPhonesAndAccountNumbers() {
        String raw = "User token=secret-jwt-123 email=john.doe@bank.com phone=+919876543210 acct=1234567890123456";
        String masked = PiiMaskingLogConverter.maskMessage(raw);
        assertEquals("User token=***MASKED*** email=jo***@bank.com phone=+91******3210 acct=1234********3456", masked);
    }
}
