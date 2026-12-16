package com.amsidh.mvc.loan.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiMaskingUtilTest {

    @Test
    void shouldMaskSecretsCompletely() {
        assertThat(PiiMaskingUtil.fullMask("superSecretToken123")).isEqualTo("***MASKED***");
        assertThat(PiiMaskingUtil.fullMask(null)).isNull();
    }

    @Test
    void shouldMaskEmailsPartially() {
        assertThat(PiiMaskingUtil.maskEmail("john.doe@company.com")).isEqualTo("jo***@company.com");
        assertThat(PiiMaskingUtil.maskEmail("ab@x.com")).isEqualTo("*@x.com");
        assertThat(PiiMaskingUtil.maskEmail("invalid-email")).isEqualTo("***MASKED***");
    }

    @Test
    void shouldMaskPhoneNumbersPartially() {
        assertThat(PiiMaskingUtil.maskPhone("+919876543210")).isEqualTo("+91******3210");
        assertThat(PiiMaskingUtil.maskPhone("9876543210")).isEqualTo("******3210");
        assertThat(PiiMaskingUtil.maskPhone("123")).isEqualTo("***MASKED***");
    }

    @Test
    void shouldMaskAccountAndCardNumbersKeepingLastFourDigits() {
        assertThat(PiiMaskingUtil.maskAccountOrCard("1234567890123456")).isEqualTo("************3456");
        assertThat(PiiMaskingUtil.maskAccountOrCard("1234")).isEqualTo("****");
        assertThat(PiiMaskingUtil.maskAccountOrCard(null)).isEqualTo("****");
    }

    @Test
    void shouldMaskSensitivePatternsInLogMessages() {
        String raw = "Auth token=abcSecret123 email=john.doe@bank.com phone=+919876543210 card=1234567890123456";
        String masked = PiiMaskingMessageConverter.maskMessage(raw);
        assertThat(masked)
                .contains("token=***MASKED***")
                .contains("jo***@bank.com")
                .contains("+91******3210")
                .contains("1234********3456");
    }
}
