package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.entity.LoanType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Secured Home Loan product rules: 8.50% p.a., 12-360 months, max 50,000,000, 0.5% processing, 0.0% foreclosure.
 */
@Service
public class HomeLoanSubService extends AbstractLoanProductSubService {

    private static final BigDecimal ANNUAL_RATE = new BigDecimal("8.50");
    private static final BigDecimal MAX_PRINCIPAL = new BigDecimal("50000000.00");
    private static final BigDecimal PROCESSING_FEE_PCT = new BigDecimal("0.50");
    private static final BigDecimal FORECLOSURE_FEE_PCT = new BigDecimal("0.00");

    @Override
    public LoanType getSupportedLoanType() {
        return LoanType.HOME;
    }

    @Override
    public BigDecimal getAnnualInterestRate() {
        return ANNUAL_RATE;
    }

    @Override
    public int getMinTenureMonths() {
        return 12;
    }

    @Override
    public int getMaxTenureMonths() {
        return 360;
    }

    @Override
    public BigDecimal getMaxPrincipalAmount() {
        return MAX_PRINCIPAL;
    }

    @Override
    public BigDecimal getProcessingFeePercentage() {
        return PROCESSING_FEE_PCT;
    }

    @Override
    public BigDecimal getForeclosureFeePercentage() {
        return FORECLOSURE_FEE_PCT;
    }

    @Override
    public boolean isCollateralRequired() {
        return true;
    }
}
