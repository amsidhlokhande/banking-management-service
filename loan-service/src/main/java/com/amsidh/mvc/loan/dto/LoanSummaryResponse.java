package com.amsidh.mvc.loan.dto;

import com.amsidh.mvc.loan.entity.AccountWatchStatus;
import com.amsidh.mvc.loan.entity.LoanStatus;
import com.amsidh.mvc.loan.entity.LoanType;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Summary representation of a loan application and servicing state.
 */
@Builder
public record LoanSummaryResponse(
        String loanNumber,
        String accountNumber,
        String customerId,
        LoanType loanType,
        LoanStatus status,
        BigDecimal principalAmount,
        BigDecimal interestRateAnnual,
        Integer tenureMonths,
        BigDecimal emiAmount,
        BigDecimal outstandingPrincipal,
        Integer remainingEmis,
        BigDecimal processingFee,
        String collateralReference,
        AccountWatchStatus accountWatchStatus,
        Instant disbursedAt,
        Instant closedAt,
        Instant createdAt
) {
}
