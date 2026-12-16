package com.amsidh.mvc.loan.dto;

import com.amsidh.mvc.loan.entity.RepaymentType;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Immutable repayment history entry DTO.
 */
@Builder
public record LoanRepaymentDto(
        String repaymentRef,
        String loanNumber,
        Integer installmentNumber,
        BigDecimal amountPaid,
        BigDecimal principalComponent,
        BigDecimal interestComponent,
        RepaymentType repaymentType,
        Instant paidAt
) {
}
