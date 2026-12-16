package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import com.amsidh.mvc.loan.service.LoanProductSubService;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Shared financial calculation and product validation template for all loan product sub-services.
 */
public abstract class AbstractLoanProductSubService implements LoanProductSubService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWELVE_HUNDRED = new BigDecimal("1200");
    private static final BigDecimal MIN_PRINCIPAL = new BigDecimal("1000.00");

    @Override
    public void validateApplication(LoanApplicationRequest request) {
        validatePrincipal(request.principalAmount());
        validateTenure(request.tenureMonths());
        validateCollateral(request.collateralReference());
    }

    /**
     * Computes exact EMI using BigDecimal formula: P * r * (1 + r)^n / ((1 + r)^n - 1).
     */
    @Override
    public BigDecimal calculateEmi(BigDecimal principal, int tenureMonths) {
        if (principal == null || principal.compareTo(BigDecimal.ZERO) <= 0 || tenureMonths <= 0) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_LOAN_VALIDATION_FAILED",
                    "Principal and tenureMonths must be positive for EMI calculation",
                    "Provide positive principalAmount and tenureMonths."
            );
        }

        BigDecimal monthlyRate = getAnnualInterestRate()
                .divide(TWELVE_HUNDRED, 16, RoundingMode.HALF_UP);
        if (monthlyRate.compareTo(BigDecimal.ZERO) == 0) {
            return principal.divide(BigDecimal.valueOf(tenureMonths), 2, RoundingMode.HALF_UP);
        }

        BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate);
        BigDecimal compoundFactor = onePlusR.pow(tenureMonths, MathContext.DECIMAL128);
        BigDecimal numerator = principal.multiply(monthlyRate, MathContext.DECIMAL128)
                .multiply(compoundFactor, MathContext.DECIMAL128);
        BigDecimal denominator = compoundFactor.subtract(BigDecimal.ONE, MathContext.DECIMAL128);

        return numerator.divide(denominator, 2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal calculateProcessingFee(BigDecimal principal) {
        return principal.multiply(getProcessingFeePercentage())
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal calculateForeclosureFee(BigDecimal outstandingPrincipal) {
        if (outstandingPrincipal == null || outstandingPrincipal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return outstandingPrincipal.multiply(getForeclosureFeePercentage())
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal calculateForeclosureTotal(BigDecimal outstandingPrincipal) {
        return outstandingPrincipal.add(calculateForeclosureFee(outstandingPrincipal))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private void validatePrincipal(BigDecimal principal) {
        if (principal == null || principal.compareTo(MIN_PRINCIPAL) < 0
                || principal.compareTo(getMaxPrincipalAmount()) > 0) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_LOAN_VALIDATION_FAILED",
                    String.format("%s loan principal must be between %s and %s",
                            getSupportedLoanType(), MIN_PRINCIPAL, getMaxPrincipalAmount()),
                    "Adjust principalAmount within the product limit."
            );
        }
    }

    private void validateTenure(Integer tenureMonths) {
        if (tenureMonths == null || tenureMonths < getMinTenureMonths() || tenureMonths > getMaxTenureMonths()) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_LOAN_VALIDATION_FAILED",
                    String.format("%s loan tenure must be between %d and %d months",
                            getSupportedLoanType(), getMinTenureMonths(), getMaxTenureMonths()),
                    "Adjust tenureMonths within the allowed product range."
            );
        }
    }

    private void validateCollateral(String collateralReference) {
        if (isCollateralRequired() && !StringUtils.hasText(collateralReference)) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_LOAN_VALIDATION_FAILED",
                    String.format("collateralReference is required for %s loans", getSupportedLoanType()),
                    "Provide a valid property or vehicle collateralReference."
            );
        }
    }
}
