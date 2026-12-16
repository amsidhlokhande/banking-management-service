package com.amsidh.mvc.card.dto;

import com.amsidh.mvc.card.entity.CardNetwork;
import com.amsidh.mvc.card.entity.CardType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Request payload to issue a new Debit or Credit card linked to an account.
 */
public record IssueCardRequest(
        @NotBlank(message = "accountNumber is required")
        @Size(min = 6, max = 32, message = "accountNumber must be between 6 and 32 characters")
        String accountNumber,

        @NotNull(message = "cardType is required")
        CardType cardType,

        @NotNull(message = "cardNetwork is required")
        CardNetwork cardNetwork,

        @DecimalMin(value = "1000.00", message = "requestedDailyLimit must be at least 1000.00")
        BigDecimal requestedDailyLimit,

        @DecimalMin(value = "10000.00", message = "requestedCreditLimit must be at least 10000.00")
        BigDecimal requestedCreditLimit
) {
}
