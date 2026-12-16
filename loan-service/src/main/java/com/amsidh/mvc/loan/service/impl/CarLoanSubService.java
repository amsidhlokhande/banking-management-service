package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.entity.LoanType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Secured Car Loan product rules: 9.25% p.a., 12-84 months, max 10,000,000, 1.0% processing, 1.0% foreclosure.
 */
@Service
public class CarLoanSubService extends AbstractLoanProductSubService {

    private static final BigDecimal ANNUAL_RATE = new BigDecimal("9.25");
    private static final BigDecimal MAX_PRINCIPAL = new BigDecimal("10000000.00");
    private static final BigDecimal PROCESSING_FEE_PCT = new BigDecimal("1.00");
    private static final BigDecimal FORECLOSURE_FEE_PCT = new BigDecimal("1.00");

    @Override
    public LoanType getSupportedLoanType() {
        return LoanType.CAR;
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
        return 84;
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
