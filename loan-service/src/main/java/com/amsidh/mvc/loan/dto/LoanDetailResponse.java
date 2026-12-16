package com.amsidh.mvc.loan.dto;

import com.amsidh.mvc.loan.entity.AccountWatchStatus;
import com.amsidh.mvc.loan.entity.LoanStatus;
import com.amsidh.mvc.loan.entity.LoanType;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Detailed loan response including repayment history and foreclosure preview.
 */
@Builder
public record LoanDetailResponse(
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
        BigDecimal foreclosurePayableEstimate,
        String collateralReference,
        AccountWatchStatus accountWatchStatus,
        Instant disbursedAt,
        Instant closedAt,
        Instant createdAt,
        List<LoanRepaymentDto> repayments
) {
}
