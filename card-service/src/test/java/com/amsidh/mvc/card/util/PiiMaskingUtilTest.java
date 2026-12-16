package com.amsidh.mvc.card.util;

import com.amsidh.mvc.card.config.PiiMaskingMessageConverter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiMaskingUtilTest {

    @Test
    void masksSecretsEmailsPhonesAccountsAndHashesValues() {
        assertThat(PiiMaskingUtil.fullMask("4321")).isEqualTo("***MASKED***");
        assertThat(PiiMaskingUtil.fullMask(null)).isNull();
        assertThat(PiiMaskingUtil.maskEmail("john.doe@company.com")).isEqualTo("jo***@company.com");
        assertThat(PiiMaskingUtil.maskPhone("+919876543210")).isEqualTo("*********3210");
        assertThat(PiiMaskingUtil.maskAccountOrCard("4532123456789012")).isEqualTo("************9012");

        String hash1 = PiiMaskingUtil.sha256Hex("4321");
        String hash2 = PiiMaskingUtil.sha256Hex("4321");
        assertThat(hash1).hasSize(64).isEqualTo(hash2).isNotEqualTo("4321");

        String maskedLog = PiiMaskingMessageConverter.maskMessage(
                "pin=4321 cvv=999 email=john.doe@company.com phone=+919876543210 card=4532123456789012");
        assertThat(maskedLog)
                .contains("pin=***MASKED***")
                .contains("cvv=***MASKED***")
                .contains("jo***@company.com")
                .contains("+91******3210")
                .contains("4532********9012")
                .doesNotContain("4321")
                .doesNotContain("999");
    }
}
