package com.amsidh.mvc.account.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiMaskingUtilTest {

    @Test
    void shouldMaskSecretsCompletely() {
        assertThat(PiiMaskingUtil.fullMask("my-secret-token")).isEqualTo("***MASKED***");
        assertThat(PiiMaskingUtil.fullMask(null)).isNull();
    }

    @Test
    void shouldMaskEmailPartially() {
        assertThat(PiiMaskingUtil.maskEmail("john.doe@company.com")).isEqualTo("jo***@company.com");
        assertThat(PiiMaskingUtil.maskEmail("ab@x.com")).isEqualTo("*@x.com");
        assertThat(PiiMaskingUtil.maskEmail("invalid")).isEqualTo("***MASKED***");
        assertThat(PiiMaskingUtil.maskEmail(null)).isEqualTo("***MASKED***");
    }

    @Test
    void shouldMaskPhonePartially() {
        assertThat(PiiMaskingUtil.maskPhone("+919876543210")).isEqualTo("+91******3210");
        assertThat(PiiMaskingUtil.maskPhone("9876543210")).isEqualTo("******3210");
        assertThat(PiiMaskingUtil.maskPhone("12")).isEqualTo("***MASKED***");
    }

    @Test
    void shouldMaskAccountPanAndAadhaar() {
        assertThat(PiiMaskingUtil.maskAccountOrCard("ACC123456789012")).isEqualTo("***********9012");
        assertThat(PiiMaskingUtil.maskAccountOrCard("1234")).isEqualTo("****");
        assertThat(PiiMaskingUtil.maskPan("ABCDE1234F")).isEqualTo("AB*****34F");
        assertThat(PiiMaskingUtil.maskPan("BAD")).isEqualTo("***MASKED***");
        assertThat(PiiMaskingUtil.maskAadhaar("123456789012")).isEqualTo("********9012");
        assertThat(PiiMaskingUtil.maskAadhaar("1234-5678-9012")).isEqualTo("********9012");
        assertThat(PiiMaskingUtil.maskAadhaar("123")).isEqualTo("***MASKED***");
    }

    @Test
    void logConverterShouldMaskFullAndPartialPiiInLogLines() {
        String raw = "password=secret123 email=john.doe@company.com phone=+919876543210 pan=ABCDE1234F aadhaar=123456789012";
        String masked = PiiMaskingLogConverter.maskMessage(raw);
        assertThat(masked).contains("password=***MASKED***");
        assertThat(masked).contains("jo***@company.com");
        assertThat(masked).contains("+91******3210");
        assertThat(masked).contains("AB*****34F");
        assertThat(masked).contains("1234********9012");
        assertThat(masked).doesNotContain("secret123");
    }
}
