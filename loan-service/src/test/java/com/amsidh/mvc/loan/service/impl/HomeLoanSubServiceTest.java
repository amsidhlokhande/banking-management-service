package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.entity.LoanType;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HomeLoanSubServiceTest {

    private final HomeLoanSubService subService = new HomeLoanSubService();

    @Test
    void shouldExposeHomeLoanParametersWithZeroForeclosureFee() {
        assertThat(subService.getSupportedLoanType()).isEqualTo(LoanType.HOME);
        assertThat(subService.getAnnualInterestRate()).isEqualByComparingTo("8.50");
        assertThat(subService.getMinTenureMonths()).isEqualTo(12);
        assertThat(subService.getMaxTenureMonths()).isEqualTo(360);
        assertThat(subService.isCollateralRequired()).isTrue();
        assertThat(subService.calculateForeclosureFee(new BigDecimal("2000000.00")))
                .isEqualByComparingTo("0.00");
    }

    @Test
    void shouldRequireCollateralAndCalculateEmiAndProcessingFee() {
        LoanApplicationRequest missingCollateral = LoanApplicationRequest.builder()
                .accountNumber("ACC-100001")
                .customerId("CUST-01")
                .loanType(LoanType.HOME)
                .principalAmount(new BigDecimal("2500000.00"))
                .tenureMonths(240)
                .build();

        assertThatThrownBy(() -> subService.validateApplication(missingCollateral))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("collateralReference");

        LoanApplicationRequest valid = LoanApplicationRequest.builder()
                .accountNumber("ACC-100001")
                .customerId("CUST-01")
                .loanType(LoanType.HOME)
                .principalAmount(new BigDecimal("2500000.00"))
                .tenureMonths(240)
                .collateralReference("PROP-BLR-9921")
                .build();

        subService.validateApplication(valid);
        assertThat(subService.calculateEmi(new BigDecimal("2500000.00"), 240))
                .isEqualByComparingTo("21695.58");
        assertThat(subService.calculateProcessingFee(new BigDecimal("2500000.00")))
                .isEqualByComparingTo("12500.00");
    }
}
