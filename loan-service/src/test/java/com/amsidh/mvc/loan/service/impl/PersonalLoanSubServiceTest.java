package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.entity.LoanType;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersonalLoanSubServiceTest {

    private final PersonalLoanSubService subService = new PersonalLoanSubService();

    @Test
    void shouldExposePersonalLoanProductParameters() {
        assertThat(subService.getSupportedLoanType()).isEqualTo(LoanType.PERSONAL);
        assertThat(subService.getAnnualInterestRate()).isEqualByComparingTo("11.50");
        assertThat(subService.getMinTenureMonths()).isEqualTo(6);
        assertThat(subService.getMaxTenureMonths()).isEqualTo(60);
        assertThat(subService.isCollateralRequired()).isFalse();
    }

    @Test
    void shouldValidateWithoutCollateralAndComputeExactEmiAndFees() {
        LoanApplicationRequest request = LoanApplicationRequest.builder()
                .accountNumber("ACC-100001")
                .customerId("CUST-01")
                .loanType(LoanType.PERSONAL)
                .principalAmount(new BigDecimal("100000.00"))
                .tenureMonths(12)
                .build();

        subService.validateApplication(request);

        assertThat(subService.calculateEmi(new BigDecimal("100000.00"), 12))
                .isEqualByComparingTo("8861.51");
        assertThat(subService.calculateProcessingFee(new BigDecimal("100000.00")))
                .isEqualByComparingTo("1500.00");
        assertThat(subService.calculateForeclosureFee(new BigDecimal("50000.00")))
                .isEqualByComparingTo("1000.00");
        assertThat(subService.calculateForeclosureTotal(new BigDecimal("50000.00")))
                .isEqualByComparingTo("51000.00");
    }

    @Test
    void shouldRejectExcessPrincipalOrInvalidTenure() {
        LoanApplicationRequest overLimit = LoanApplicationRequest.builder()
                .accountNumber("ACC-100001")
                .customerId("CUST-01")
                .loanType(LoanType.PERSONAL)
                .principalAmount(new BigDecimal("3000000.00"))
                .tenureMonths(24)
                .build();

        assertThatThrownBy(() -> subService.validateApplication(overLimit))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("principal");

        LoanApplicationRequest badTenure = LoanApplicationRequest.builder()
                .accountNumber("ACC-100001")
                .customerId("CUST-01")
                .loanType(LoanType.PERSONAL)
                .principalAmount(new BigDecimal("50000.00"))
                .tenureMonths(3)
                .build();

        assertThatThrownBy(() -> subService.validateApplication(badTenure))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("tenure");
    }
}
