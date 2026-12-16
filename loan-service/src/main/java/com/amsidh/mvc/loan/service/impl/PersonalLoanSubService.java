package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.entity.LoanType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Unsecured Personal Loan product rules: 11.50% p.a., 6-60 months, max 2,500,000, 1.5% processing, 2.0% foreclosure.
 */
@Service
public class PersonalLoanSubService extends AbstractLoanProductSubService {

    private static final BigDecimal ANNUAL_RATE = new BigDecimal("11.50");
    private static final BigDecimal MAX_PRINCIPAL = new BigDecimal("2500000.00");
    private static final BigDecimal PROCESSING_FEE_PCT = new BigDecimal("1.50");
    private static final BigDecimal FORECLOSURE_FEE_PCT = new BigDecimal("2.00");

    @Override
    public LoanType getSupportedLoanType() {
        return LoanType.PERSONAL;
    }

    @Override
    public BigDecimal getAnnualInterestRate() {
        return ANNUAL_RATE;
    }

    @Override
    public int getMinTenureMonths() {
        return 6;
    }

    @Override
    public int getMaxTenureMonths() {
        return 60;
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
        return false;
    }
}
