package com.amsidh.mvc.loan.dto;

import jakarta.validation.constraints.Size;
import lombok.Builder;

/**
 * Optional metadata payload when paying a monthly EMI installment.
 */
@Builder
public record EmiRepaymentRequest(
        @Size(max = 40, message = "paymentChannel must not exceed 40 characters")
        String paymentChannel,

        @Size(max = 200, message = "remarks must not exceed 200 characters")
        String remarks
) {
}
