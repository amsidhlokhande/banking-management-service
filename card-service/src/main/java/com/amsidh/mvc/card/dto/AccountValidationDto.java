package com.amsidh.mvc.card.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * Validation payload returned by account-service for card eligibility and debit balance verification.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AccountValidationDto(
        String accountNumber,
        String customerId,
        String accountType,
        @JsonAlias("accountStatus")
        String status,
        String kycStatus,
        BigDecimal balance,
        BigDecimal overdraftLimit,
        boolean eligibleForCard
) {
}
