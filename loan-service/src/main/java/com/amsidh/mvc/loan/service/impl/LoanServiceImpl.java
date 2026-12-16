package com.amsidh.mvc.loan.service.impl;

import com.amsidh.mvc.loan.client.AccountServiceClient;
import com.amsidh.mvc.loan.dto.AccountValidationDto;
import com.amsidh.mvc.loan.dto.EmiRepaymentRequest;
import com.amsidh.mvc.loan.dto.LoanApplicationRequest;
import com.amsidh.mvc.loan.dto.LoanDetailResponse;
import com.amsidh.mvc.loan.dto.LoanRepaymentDto;
import com.amsidh.mvc.loan.dto.LoanSummaryResponse;
import com.amsidh.mvc.loan.dto.PageResponse;
import com.amsidh.mvc.loan.entity.AccountWatchStatus;
import com.amsidh.mvc.loan.entity.LoanApplication;
import com.amsidh.mvc.loan.entity.LoanRepayment;
import com.amsidh.mvc.loan.entity.LoanStatus;
import com.amsidh.mvc.loan.entity.LoanType;
import com.amsidh.mvc.loan.entity.RepaymentType;
import com.amsidh.mvc.loan.exception.BaseBusinessException;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import com.amsidh.mvc.loan.exception.ResourceNotFoundException;
import com.amsidh.mvc.loan.messaging.LoanDomainEvent;
import com.amsidh.mvc.loan.messaging.LoanEventProducer;
import com.amsidh.mvc.loan.repository.LoanApplicationRepository;
import com.amsidh.mvc.loan.repository.LoanRepaymentRepository;
import com.amsidh.mvc.loan.security.SecurityContextHelper;
import com.amsidh.mvc.loan.service.LoanProductSubService;
import com.amsidh.mvc.loan.service.LoanService;
import com.amsidh.mvc.loan.util.PiiMaskingUtil;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

/**
 * Orchestrates loan origination, account validation, product sub-services, servicing, and events.
 */
@Service
@Slf4j
public class LoanServiceImpl implements LoanService {

    private static final BigDecimal TWELVE_HUNDRED = new BigDecimal("1200");

    private final LoanApplicationRepository loanRepository;
    private final LoanRepaymentRepository repaymentRepository;
    private final AccountServiceClient accountServiceClient;
    private final LoanEventProducer loanEventProducer;
    private final Executor tracedAsyncExecutor;
    private final Map<LoanType, LoanProductSubService> subServices;

    public LoanServiceImpl(
            LoanApplicationRepository loanRepository,
            LoanRepaymentRepository repaymentRepository,
            AccountServiceClient accountServiceClient,
            LoanEventProducer loanEventProducer,
            @Qualifier("tracedAsyncExecutor") Executor tracedAsyncExecutor,
            List<LoanProductSubService> productSubServices) {
        this.loanRepository = loanRepository;
        this.repaymentRepository = repaymentRepository;
        this.accountServiceClient = accountServiceClient;
        this.loanEventProducer = loanEventProducer;
        this.tracedAsyncExecutor = tracedAsyncExecutor;
        this.subServices = new EnumMap<>(LoanType.class);
        for (LoanProductSubService subService : productSubServices) {
            this.subServices.put(subService.getSupportedLoanType(), subService);
        }
    }

    @Override
    @Transactional
    public LoanSummaryResponse applyForLoan(LoanApplicationRequest request) {
        SecurityContextHelper.assertOwnerOrStaff(request.customerId());
        AccountValidationDto validation = validateAccountEligibility(request.accountNumber(), request.customerId());
        log.info("Validated eligible account={} status={} kycStatus={}",
                PiiMaskingUtil.maskAccountOrCard(validation.accountNumber()),
                validation.status(),
                validation.kycStatus());

        LoanProductSubService subService = getSubService(request.loanType());
        subService.validateApplication(request);

        BigDecimal principal = request.principalAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal emi = subService.calculateEmi(principal, request.tenureMonths());
        BigDecimal processingFee = subService.calculateProcessingFee(principal);

        LoanApplication entity = LoanApplication.builder()
                .loanNumber(generateReference("LN"))
                .accountNumber(request.accountNumber())
                .customerId(request.customerId())
                .loanType(request.loanType())
                .status(LoanStatus.APPLIED)
                .principalAmount(principal)
                .interestRateAnnual(subService.getAnnualInterestRate())
                .tenureMonths(request.tenureMonths())
                .emiAmount(emi)
                .outstandingPrincipal(principal)
                .remainingEmis(request.tenureMonths())
                .processingFee(processingFee)
                .collateralReference(request.collateralReference())
                .accountWatchStatus(AccountWatchStatus.NORMAL)
                .build();

        LoanApplication saved = loanRepository.save(entity);
        log.info("Created loan application loanNumber={} loanType={} account={} principal={}",
                saved.getLoanNumber(), saved.getLoanType(),
                PiiMaskingUtil.maskAccountOrCard(saved.getAccountNumber()), saved.getPrincipalAmount());
        return toSummary(saved);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "loanDetails", key = "#loanNumber")
    public LoanSummaryResponse disburseLoan(String loanNumber) {
        LoanApplication loan = findLoanOrThrow(loanNumber);
        if (loan.getStatus() != LoanStatus.APPLIED && loan.getStatus() != LoanStatus.APPROVED) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_LOAN_INVALID_STATE",
                    "Loan cannot be disbursed from current status: " + loan.getStatus(),
                    "Only APPLIED or APPROVED loans can be disbursed."
            );
        }
        if (loan.getAccountWatchStatus() == AccountWatchStatus.ACCOUNT_DORMANT_ALERT) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_ACCOUNT_INELIGIBLE",
                    "Loan disbursement blocked due to ACCOUNT_DORMANT_ALERT on linked account",
                    "Reactivate the linked bank account before disbursing."
            );
        }

        validateAccountEligibility(loan.getAccountNumber(), loan.getCustomerId());

        loan.setStatus(LoanStatus.DISBURSED);
        loan.setDisbursedAt(Instant.now());
        LoanApplication saved = loanRepository.save(loan);

        publishEvent("LOAN_DISBURSED", saved, saved.getPrincipalAmount());
        log.info("Disbursed loanNumber={} account={} amount={}",
                saved.getLoanNumber(),
                PiiMaskingUtil.maskAccountOrCard(saved.getAccountNumber()),
                saved.getPrincipalAmount());
        return toSummary(saved);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "loanDetails", key = "#loanNumber")
    public LoanRepaymentDto repayEmi(String loanNumber, EmiRepaymentRequest request) {
        LoanApplication loan = findLoanOrThrow(loanNumber);
        SecurityContextHelper.assertOwnerOrStaff(loan.getCustomerId());
        if (loan.getStatus() != LoanStatus.DISBURSED || loan.getRemainingEmis() <= 0) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_LOAN_INVALID_STATE",
                    "EMI repayment requires an active DISBURSED loan with remaining EMIs",
                    "Check loan status and remainingEmis before initiating repayment."
            );
        }

        BigDecimal monthlyRate = loan.getInterestRateAnnual().divide(TWELVE_HUNDRED, 16, RoundingMode.HALF_UP);
        BigDecimal outstanding = loan.getOutstandingPrincipal().setScale(2, RoundingMode.HALF_UP);
        BigDecimal interestComponent = outstanding.multiply(monthlyRate).setScale(2, RoundingMode.HALF_UP);

        boolean finalInstallment = loan.getRemainingEmis() == 1;
        BigDecimal principalComponent = finalInstallment
                ? outstanding
                : loan.getEmiAmount().subtract(interestComponent).min(outstanding).max(BigDecimal.ZERO)
                        .setScale(2, RoundingMode.HALF_UP);
        BigDecimal amountPaid = principalComponent.add(interestComponent).setScale(2, RoundingMode.HALF_UP);
        BigDecimal newOutstanding = finalInstallment
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : outstanding.subtract(principalComponent).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        int newRemainingEmis = loan.getRemainingEmis() - 1;
        int installmentNumber = loan.getTenureMonths() - newRemainingEmis;

        loan.setOutstandingPrincipal(newOutstanding);
        loan.setRemainingEmis(newRemainingEmis);
        boolean closed = newRemainingEmis == 0 || newOutstanding.compareTo(BigDecimal.ZERO) == 0;
        if (closed) {
            loan.setStatus(LoanStatus.CLOSED);
            loan.setRemainingEmis(0);
            loan.setOutstandingPrincipal(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            loan.setClosedAt(Instant.now());
        }
        loanRepository.save(loan);

        LoanRepayment repayment = repaymentRepository.save(LoanRepayment.builder()
                .repaymentRef(generateReference("REP"))
                .loanNumber(loan.getLoanNumber())
                .installmentNumber(installmentNumber)
                .amountPaid(amountPaid)
                .principalComponent(principalComponent)
                .interestComponent(interestComponent)
                .repaymentType(RepaymentType.EMI)
                .paidAt(Instant.now())
                .build());

        publishEvent("EMI_PAID", loan, amountPaid);
        if (closed) {
            publishEvent("LOAN_CLOSED", loan, amountPaid);
        }

        log.info("Recorded EMI repaymentRef={} loanNumber={} installment={} amountPaid={} remainingEmis={}",
                repayment.getRepaymentRef(), loan.getLoanNumber(), installmentNumber, amountPaid, loan.getRemainingEmis());
        return toRepaymentDto(repayment);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "loanDetails", key = "#loanNumber")
    public LoanRepaymentDto forecloseLoan(String loanNumber) {
        LoanApplication loan = findLoanOrThrow(loanNumber);
        SecurityContextHelper.assertOwnerOrStaff(loan.getCustomerId());
        if (loan.getStatus() != LoanStatus.DISBURSED) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_LOAN_INVALID_STATE",
                    "Only DISBURSED loans can be foreclosed; current status=" + loan.getStatus(),
                    "Verify the loan is currently DISBURSED."
            );
        }

        LoanProductSubService subService = getSubService(loan.getLoanType());
        BigDecimal principalToClear = loan.getOutstandingPrincipal().setScale(2, RoundingMode.HALF_UP);
        BigDecimal foreclosureFee = subService.calculateForeclosureFee(principalToClear);
        BigDecimal totalPayable = principalToClear.add(foreclosureFee).setScale(2, RoundingMode.HALF_UP);
        int installmentNumber = loan.getTenureMonths() - loan.getRemainingEmis() + 1;

        loan.setOutstandingPrincipal(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        loan.setRemainingEmis(0);
        loan.setStatus(LoanStatus.CLOSED);
        loan.setClosedAt(Instant.now());
        loanRepository.save(loan);

        LoanRepayment repayment = repaymentRepository.save(LoanRepayment.builder()
                .repaymentRef(generateReference("FCL"))
                .loanNumber(loan.getLoanNumber())
                .installmentNumber(installmentNumber)
                .amountPaid(totalPayable)
                .principalComponent(principalToClear)
                .interestComponent(foreclosureFee)
                .repaymentType(RepaymentType.FORECLOSURE)
                .paidAt(Instant.now())
                .build());

        publishEvent("LOAN_CLOSED", loan, totalPayable);
        log.info("Foreclosed loanNumber={} repaymentRef={} totalPayable={} fee={}",
                loan.getLoanNumber(), repayment.getRepaymentRef(), totalPayable, foreclosureFee);
        return toRepaymentDto(repayment);
    }

    @Override
    @Cacheable(cacheNames = "loanDetails", key = "#loanNumber")
    public LoanDetailResponse getLoanDetails(String loanNumber) {
        LoanApplication loan = findLoanOrThrow(loanNumber);

        CompletableFuture<List<LoanRepaymentDto>> repaymentsFuture = CompletableFuture.supplyAsync(
                () -> repaymentRepository.findByLoanNumberOrderByInstallmentNumberAsc(loanNumber)
                        .stream()
                        .map(this::toRepaymentDto)
                        .toList(),
                tracedAsyncExecutor
        );

        CompletableFuture<BigDecimal> foreclosureFuture = CompletableFuture.supplyAsync(
                () -> loan.getStatus() == LoanStatus.DISBURSED
                        ? getSubService(loan.getLoanType()).calculateForeclosureTotal(loan.getOutstandingPrincipal())
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                tracedAsyncExecutor
        );

        try {
            CompletableFuture.allOf(repaymentsFuture, foreclosureFuture).join();
            return LoanDetailResponse.builder()
                    .loanNumber(loan.getLoanNumber())
                    .accountNumber(loan.getAccountNumber())
                    .customerId(loan.getCustomerId())
                    .loanType(loan.getLoanType())
                    .status(loan.getStatus())
                    .principalAmount(loan.getPrincipalAmount())
                    .interestRateAnnual(loan.getInterestRateAnnual())
                    .tenureMonths(loan.getTenureMonths())
                    .emiAmount(loan.getEmiAmount())
                    .outstandingPrincipal(loan.getOutstandingPrincipal())
                    .remainingEmis(loan.getRemainingEmis())
                    .processingFee(loan.getProcessingFee())
                    .foreclosurePayableEstimate(foreclosureFuture.join())
                    .collateralReference(loan.getCollateralReference())
                    .accountWatchStatus(loan.getAccountWatchStatus())
                    .disbursedAt(loan.getDisbursedAt())
                    .closedAt(loan.getClosedAt())
                    .createdAt(loan.getCreatedAt())
                    .repayments(repaymentsFuture.join())
                    .build();
        } catch (CompletionException ex) {
            if (ex.getCause() instanceof BaseBusinessException businessEx) {
                throw businessEx;
            }
            throw ex;
        }
    }

    @Override
    public PageResponse<LoanSummaryResponse> getLoansByAccount(String accountNumber, Pageable pageable) {
        if (!SecurityContextHelper.isPrivilegedStaffOrService()) {
            AccountValidationDto validation = accountServiceClient.validateAccount(accountNumber);
            SecurityContextHelper.assertOwnerOrStaff(validation.customerId());
        }
        Page<LoanApplication> page = loanRepository.findByAccountNumber(accountNumber, pageable);
        List<LoanSummaryResponse> items = page.getContent().stream()
                .map(this::toSummary)
                .toList();
        return PageResponse.<LoanSummaryResponse>builder()
                .content(items)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    private AccountValidationDto validateAccountEligibility(String accountNumber, String customerId) {
        AccountValidationDto validation = accountServiceClient.validateAccount(accountNumber);
        if (!validation.eligibleForLoan()) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_ACCOUNT_INELIGIBLE",
                    "Account is not eligible for loan processing: " + (validation.reason() != null ? validation.reason() : validation.status()),
                    "Ensure the account is ACTIVE and KYC is VERIFIED."
            );
        }
        if (StringUtils.hasText(validation.customerId()) && !validation.customerId().equals(customerId)) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_ACCOUNT_INELIGIBLE",
                    "Provided customerId does not match the registered owner of account "
                            + PiiMaskingUtil.maskAccountOrCard(accountNumber),
                    "Submit the application using the account owner's customerId."
            );
        }
        return validation;
    }

    private LoanApplication findLoanOrThrow(String loanNumber) {
        return loanRepository.findByLoanNumber(loanNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ERR_LOAN_NOT_FOUND",
                        "Loan not found for loanNumber: " + loanNumber,
                        "Verify the loanNumber and retry."
                ));
    }

    private LoanProductSubService getSubService(LoanType loanType) {
        LoanProductSubService subService = subServices.get(loanType);
        if (subService == null) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_LOAN_VALIDATION_FAILED",
                    "Unsupported loanType: " + loanType,
                    "Supported loan types are PERSONAL, HOME, CAR."
            );
        }
        return subService;
    }

    private void publishEvent(String eventType, LoanApplication loan, BigDecimal amount) {
        loanEventProducer.publish(LoanDomainEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .loanNumber(loan.getLoanNumber())
                .accountNumber(loan.getAccountNumber())
                .customerId(loan.getCustomerId())
                .loanType(loan.getLoanType())
                .amount(amount)
                .occurredAt(Instant.now())
                .correlationId(MDC.get("correlationId"))
                .build());
    }

    private LoanSummaryResponse toSummary(LoanApplication loan) {
        return LoanSummaryResponse.builder()
                .loanNumber(loan.getLoanNumber())
                .accountNumber(loan.getAccountNumber())
                .customerId(loan.getCustomerId())
                .loanType(loan.getLoanType())
                .status(loan.getStatus())
                .principalAmount(loan.getPrincipalAmount())
                .interestRateAnnual(loan.getInterestRateAnnual())
                .tenureMonths(loan.getTenureMonths())
                .emiAmount(loan.getEmiAmount())
                .outstandingPrincipal(loan.getOutstandingPrincipal())
                .remainingEmis(loan.getRemainingEmis())
                .processingFee(loan.getProcessingFee())
                .collateralReference(loan.getCollateralReference())
                .accountWatchStatus(loan.getAccountWatchStatus())
                .disbursedAt(loan.getDisbursedAt())
                .closedAt(loan.getClosedAt())
                .createdAt(loan.getCreatedAt())
                .build();
    }

    private LoanRepaymentDto toRepaymentDto(LoanRepayment repayment) {
        return LoanRepaymentDto.builder()
                .repaymentRef(repayment.getRepaymentRef())
                .loanNumber(repayment.getLoanNumber())
                .installmentNumber(repayment.getInstallmentNumber())
                .amountPaid(repayment.getAmountPaid())
                .principalComponent(repayment.getPrincipalComponent())
                .interestComponent(repayment.getInterestComponent())
                .repaymentType(repayment.getRepaymentType())
                .paidAt(repayment.getPaidAt())
                .build();
    }

    private String generateReference(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}
