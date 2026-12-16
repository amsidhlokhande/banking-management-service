package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.entity.LoanType;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CarLoanSubServiceTest {

    private final CarLoanSubService subService = new CarLoanSubService();

    @Test
    void shouldExposeCarLoanParameters() {
        assertThat(subService.getSupportedLoanType()).isEqualTo(LoanType.CAR);
        assertThat(subService.getAnnualInterestRate()).isEqualByComparingTo("9.25");
        assertThat(subService.getMinTenureMonths()).isEqualTo(12);
        assertThat(subService.getMaxTenureMonths()).isEqualTo(84);
        assertThat(subService.isCollateralRequired()).isTrue();
    }

    @Test
    void shouldRequireVehicleCollateralAndComputeFees() {
        LoanApplicationRequest noCollateral = LoanApplicationRequest.builder()
                .accountNumber("ACC-100002")
                .customerId("CUST-02")
                .loanType(LoanType.CAR)
                .principalAmount(new BigDecimal("800000.00"))
                .tenureMonths(60)
                .build();

        assertThatThrownBy(() -> subService.validateApplication(noCollateral))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("collateralReference");

        LoanApplicationRequest valid = LoanApplicationRequest.builder()
                .accountNumber("ACC-100002")
                .customerId("CUST-02")
                .loanType(LoanType.CAR)
                .principalAmount(new BigDecimal("800000.00"))
                .tenureMonths(60)
                .collateralReference("KA01AB1234")
                .build();

        subService.validateApplication(valid);
        assertThat(subService.calculateEmi(new BigDecimal("800000.00"), 60))
                .isEqualByComparingTo("16703.92");
        assertThat(subService.calculateProcessingFee(new BigDecimal("800000.00")))
                .isEqualByComparingTo("8000.00");
        assertThat(subService.calculateForeclosureFee(new BigDecimal("400000.00")))
                .isEqualByComparingTo("4000.00");
    }
}
