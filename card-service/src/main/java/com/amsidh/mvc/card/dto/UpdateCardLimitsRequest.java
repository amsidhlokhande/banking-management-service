package com.amsidh.mvc.card.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Request payload to update card daily spend limit and optional credit limit.
 */
public record UpdateCardLimitsRequest(
        @NotNull(message = "dailyLimit is required")
        @DecimalMin(value = "1000.00", message = "dailyLimit must be at least 1000.00")
        BigDecimal dailyLimit,

        @DecimalMin(value = "10000.00", message = "creditLimit must be at least 10000.00")
        BigDecimal creditLimit
) {
}
