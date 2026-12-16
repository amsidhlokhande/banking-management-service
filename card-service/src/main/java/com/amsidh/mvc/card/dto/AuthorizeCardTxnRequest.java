package com.amsidh.mvc.card.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Request payload to authorize a card spend transaction.
 */
public record AuthorizeCardTxnRequest(
        @NotBlank(message = "merchantName is required")
        @Size(max = 120, message = "merchantName must not exceed 120 characters")
        String merchantName,

        @NotNull(message = "amount is required")
        @DecimalMin(value = "0.01", message = "amount must be greater than zero")
        BigDecimal amount,

        @Pattern(regexp = "^\\d{4}$", message = "pin must be exactly 4 digits when provided")
        String pin
) {
}
