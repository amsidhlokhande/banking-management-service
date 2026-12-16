package com.amsidh.mvc.loan.service;

import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.entity.LoanType;

import java.math.BigDecimal;

/**
 * Strategy contract for loan product-specific rules, fees, and EMI math.
 */
public interface LoanProductSubService {

    LoanType getSupportedLoanType();

    BigDecimal getAnnualInterestRate();

    int getMinTenureMonths();

    int getMaxTenureMonths();

    BigDecimal getMaxPrincipalAmount();

    BigDecimal getProcessingFeePercentage();

    BigDecimal getForeclosureFeePercentage();

    boolean isCollateralRequired();

    void validateApplication(LoanApplicationRequest request);

    BigDecimal calculateEmi(BigDecimal principal, int tenureMonths);

    BigDecimal calculateProcessingFee(BigDecimal principal);

    BigDecimal calculateForeclosureFee(BigDecimal outstandingPrincipal);

    BigDecimal calculateForeclosureTotal(BigDecimal outstandingPrincipal);
}
