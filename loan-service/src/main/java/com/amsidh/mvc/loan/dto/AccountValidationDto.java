package com.amsidh.mvc.loan.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;

import java.math.BigDecimal;

/**
 * Contract DTO returned by account-service GET /api/v1/accounts/{accountNumber}/validation.
 */
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public record AccountValidationDto(
        String accountNumber,
        String customerId,
        String accountType,
        @JsonAlias("accountStatus")
        String status,
        String kycStatus,
        boolean eligibleForLoan,
        BigDecimal balance,
        String reason
) {
}
