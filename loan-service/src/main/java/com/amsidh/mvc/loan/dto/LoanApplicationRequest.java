package com.amsidh.mvc.loan.dto;

import com.amsidh.mvc.loan.entity.LoanType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.math.BigDecimal;

/**
 * Request payload to apply for a Personal, Home, or Car loan.
 */
@Builder
public record LoanApplicationRequest(
        @NotBlank(message = "accountNumber is required")
        @Size(max = 40, message = "accountNumber must not exceed 40 characters")
        String accountNumber,

        @NotBlank(message = "customerId is required")
        @Size(max = 50, message = "customerId must not exceed 50 characters")
        String customerId,

        @NotNull(message = "loanType is required (PERSONAL, HOME, CAR)")
        LoanType loanType,

        @NotNull(message = "principalAmount is required")
        @DecimalMin(value = "1000.00", message = "principalAmount must be at least 1000.00")
        BigDecimal principalAmount,

        @NotNull(message = "tenureMonths is required")
        @Min(value = 1, message = "tenureMonths must be positive")
        Integer tenureMonths,

        @Size(max = 120, message = "collateralReference must not exceed 120 characters")
        String collateralReference
) {
}
