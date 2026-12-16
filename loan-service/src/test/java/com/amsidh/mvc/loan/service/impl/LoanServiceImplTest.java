package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.client.AccountServiceClient;
import com.amsidh.mvc.loan.dto.AccountValidationDto;
import com.amsidh.mvc.loan.dto.EmiRepaymentRequest;
import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.dto.LoanDetailResponse;
import com.amsidh.mvc.loan.dto.LoanRepaymentDto;
import com.amsidh.mvc.loan.dto.LoanSummaryResponse;
import com.amsidh.mvc.loan.entity.AccountWatchStatus;
import com.amsidh.mvc.loan.entity.LoanApplication;
import com.amsidh.mvc.loan.entity.LoanRepayment;
import com.amsidh.mvc.loan.entity.LoanStatus;
import com.amsidh.mvc.loan.entity.LoanType;
import com.amsidh.mvc.loan.entity.RepaymentType;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import com.amsidh.mvc.loan.exception.ResourceNotFoundException;
import com.amsidh.mvc.loan.messaging.LoanDomainEvent;
import com.amsidh.mvc.loan.messaging.LoanEventProducer;
import com.amsidh.mvc.loan.repository.LoanApplicationRepository;
import com.amsidh.mvc.loan.repository.LoanRepaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanServiceImplTest {

    @Mock
    private LoanApplicationRepository loanRepository;

    @Mock
    private LoanRepaymentRepository repaymentRepository;

    @Mock
    private AccountServiceClient accountServiceClient;

    @Mock
    private LoanEventProducer loanEventProducer;

    private LoanServiceImpl loanService;

    @BeforeEach
    void setUp() {
        Executor directExecutor = Runnable::run;
        loanService = new LoanServiceImpl(
                loanRepository,
                repaymentRepository,
                accountServiceClient,
                loanEventProducer,
                directExecutor,
                List.of(new PersonalLoanSubService(), new HomeLoanSubService(), new CarLoanSubService())
        );
    }

    @Test
    void applyForLoanShouldValidateAccountAndPersistAppliedLoan() {
        when(accountServiceClient.validateAccount("ACC-1001")).thenReturn(AccountValidationDto.builder()
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .status("ACTIVE")
                .kycStatus("VERIFIED")
                .eligibleForLoan(true)
                .build());
        when(loanRepository.save(any(LoanApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanApplicationRequest request = LoanApplicationRequest.builder()
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .loanType(LoanType.PERSONAL)
                .principalAmount(new BigDecimal("100000.00"))
                .tenureMonths(12)
                .build();

        LoanSummaryResponse response = loanService.applyForLoan(request);

        assertThat(response.loanNumber()).startsWith("LN-");
        assertThat(response.status()).isEqualTo(LoanStatus.APPLIED);
        assertThat(response.emiAmount()).isEqualByComparingTo("8861.51");
        assertThat(response.processingFee()).isEqualByComparingTo("1500.00");
        assertThat(response.remainingEmis()).isEqualTo(12);
    }

    @Test
    void applyForLoanShouldFailWhenAccountIneligible() {
        when(accountServiceClient.validateAccount("ACC-1001")).thenReturn(AccountValidationDto.builder()
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .status("DORMANT")
                .kycStatus("VERIFIED")
                .eligibleForLoan(false)
                .reason("Account is dormant")
                .build());

        LoanApplicationRequest request = LoanApplicationRequest.builder()
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .loanType(LoanType.PERSONAL)
                .principalAmount(new BigDecimal("50000.00"))
                .tenureMonths(12)
                .build();

        assertThatThrownBy(() -> loanService.applyForLoan(request))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("not eligible");
    }

    @Test
    void disburseLoanShouldBlockWhenAccountDormantAlertActive() {
        LoanApplication loan = LoanApplication.builder()
                .loanNumber("LN-111")
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .loanType(LoanType.PERSONAL)
                .status(LoanStatus.APPLIED)
                .accountWatchStatus(AccountWatchStatus.ACCOUNT_DORMANT_ALERT)
                .build();

        when(loanRepository.findByLoanNumber("LN-111")).thenReturn(Optional.of(loan));

        assertThatThrownBy(() -> loanService.disburseLoan("LN-111"))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("ACCOUNT_DORMANT_ALERT");
    }

    @Test
    void disburseLoanShouldTransitionToDisbursedAndPublishEvent() {
        LoanApplication loan = LoanApplication.builder()
                .loanNumber("LN-222")
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .loanType(LoanType.HOME)
                .status(LoanStatus.APPLIED)
                .principalAmount(new BigDecimal("1000000.00"))
                .accountWatchStatus(AccountWatchStatus.NORMAL)
                .build();

        when(loanRepository.findByLoanNumber("LN-222")).thenReturn(Optional.of(loan));
        when(accountServiceClient.validateAccount("ACC-1001")).thenReturn(AccountValidationDto.builder()
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .eligibleForLoan(true)
                .build());
        when(loanRepository.save(any(LoanApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanSummaryResponse response = loanService.disburseLoan("LN-222");

        assertThat(response.status()).isEqualTo(LoanStatus.DISBURSED);
        assertThat(response.disbursedAt()).isNotNull();

        ArgumentCaptor<LoanDomainEvent> captor = ArgumentCaptor.forClass(LoanDomainEvent.class);
        verify(loanEventProducer).publish(captor.capture());
        assertThat(captor.getValue().eventType()).isEqualTo("LOAN_DISBURSED");
        assertThat(captor.getValue().amount()).isEqualByComparingTo("1000000.00");
    }

    @Test
    void repayEmiShouldCloseLoanOnFinalInstallment() {
        LoanApplication loan = LoanApplication.builder()
                .loanNumber("LN-333")
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .loanType(LoanType.PERSONAL)
                .status(LoanStatus.DISBURSED)
                .principalAmount(new BigDecimal("100000.00"))
                .interestRateAnnual(new BigDecimal("11.50"))
                .tenureMonths(12)
                .emiAmount(new BigDecimal("8861.51"))
                .outstandingPrincipal(new BigDecimal("8777.39"))
                .remainingEmis(1)
                .build();

        when(loanRepository.findByLoanNumber("LN-333")).thenReturn(Optional.of(loan));
        when(loanRepository.save(any(LoanApplication.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repaymentRepository.save(any(LoanRepayment.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanRepaymentDto dto = loanService.repayEmi("LN-333", EmiRepaymentRequest.builder().build());

        assertThat(dto.repaymentType()).isEqualTo(RepaymentType.EMI);
        assertThat(dto.installmentNumber()).isEqualTo(12);
        assertThat(loan.getStatus()).isEqualTo(LoanStatus.CLOSED);
        assertThat(loan.getRemainingEmis()).isZero();
        assertThat(loan.getOutstandingPrincipal()).isEqualByComparingTo("0.00");
        verify(loanEventProducer, times(2)).publish(any(LoanDomainEvent.class));
    }

    @Test
    void forecloseLoanShouldApplyProductForeclosureFeeAndCloseLoan() {
        LoanApplication loan = LoanApplication.builder()
                .loanNumber("LN-444")
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .loanType(LoanType.CAR)
                .status(LoanStatus.DISBURSED)
                .tenureMonths(60)
                .remainingEmis(40)
                .outstandingPrincipal(new BigDecimal("500000.00"))
                .build();

        when(loanRepository.findByLoanNumber("LN-444")).thenReturn(Optional.of(loan));
        when(loanRepository.save(any(LoanApplication.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repaymentRepository.save(any(LoanRepayment.class))).thenAnswer(inv -> inv.getArgument(0));

        LoanRepaymentDto dto = loanService.forecloseLoan("LN-444");

        assertThat(dto.repaymentType()).isEqualTo(RepaymentType.FORECLOSURE);
        assertThat(dto.principalComponent()).isEqualByComparingTo("500000.00");
        assertThat(dto.interestComponent()).isEqualByComparingTo("5000.00");
        assertThat(dto.amountPaid()).isEqualByComparingTo("505000.00");
        assertThat(loan.getStatus()).isEqualTo(LoanStatus.CLOSED);
    }

    @Test
    void getLoanDetailsShouldFetchRepaymentsAndEstimateAsynchronously() {
        LoanApplication loan = LoanApplication.builder()
                .loanNumber("LN-555")
                .accountNumber("ACC-1001")
                .customerId("CUST-1001")
                .loanType(LoanType.PERSONAL)
                .status(LoanStatus.DISBURSED)
                .principalAmount(new BigDecimal("100000.00"))
                .interestRateAnnual(new BigDecimal("11.50"))
                .tenureMonths(12)
                .emiAmount(new BigDecimal("8861.51"))
                .outstandingPrincipal(new BigDecimal("50000.00"))
                .remainingEmis(6)
                .processingFee(new BigDecimal("1500.00"))
                .accountWatchStatus(AccountWatchStatus.NORMAL)
                .build();

        when(loanRepository.findByLoanNumber("LN-555")).thenReturn(Optional.of(loan));
        when(repaymentRepository.findByLoanNumberOrderByInstallmentNumberAsc("LN-555"))
                .thenReturn(List.of(LoanRepayment.builder()
                        .repaymentRef("REP-1")
                        .loanNumber("LN-555")
                        .installmentNumber(1)
                        .amountPaid(new BigDecimal("8861.51"))
                        .principalComponent(new BigDecimal("7903.18"))
                        .interestComponent(new BigDecimal("958.33"))
                        .repaymentType(RepaymentType.EMI)
                        .paidAt(Instant.now())
                        .build()));

        LoanDetailResponse detail = loanService.getLoanDetails("LN-555");

        assertThat(detail.repayments()).hasSize(1);
        assertThat(detail.foreclosurePayableEstimate()).isEqualByComparingTo("51000.00");
    }

    @Test
    void shouldThrowResourceNotFoundForUnknownLoan() {
        when(loanRepository.findByLoanNumber("LN-MISSING")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> loanService.getLoanDetails("LN-MISSING"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
