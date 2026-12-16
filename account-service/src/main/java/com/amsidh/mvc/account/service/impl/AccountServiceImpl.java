package com.amsidh.mvc.account.service.impl;

import com.amsidh.mvc.account.dto.AccountSummaryResponse;
import com.amsidh.mvc.account.dto.AccountTransactionRequest;
import com.amsidh.mvc.account.dto.AccountTransactionResponse;
import com.amsidh.mvc.account.dto.AccountValidationResponse;
import com.amsidh.mvc.account.dto.CreateAccountRequest;
import com.amsidh.mvc.account.dto.DormancySweepResponse;
import com.amsidh.mvc.account.dto.DormancyUpdateRequest;
import com.amsidh.mvc.account.dto.PageResponse;
import com.amsidh.mvc.account.dto.UpdateKycRequest;
import com.amsidh.mvc.account.entity.AccountStatus;
import com.amsidh.mvc.account.entity.AccountTransaction;
import com.amsidh.mvc.account.entity.AccountType;
import com.amsidh.mvc.account.entity.BankAccount;
import com.amsidh.mvc.account.entity.CustomerKyc;
import com.amsidh.mvc.account.entity.KycStatus;
import com.amsidh.mvc.account.entity.TransactionChannel;
import com.amsidh.mvc.account.entity.TransactionType;
import com.amsidh.mvc.account.exception.BusinessValidationException;
import com.amsidh.mvc.account.exception.DuplicateRequestException;
import com.amsidh.mvc.account.exception.ResourceNotFoundException;
import com.amsidh.mvc.account.messaging.AccountEventProducer;
import com.amsidh.mvc.account.repository.AccountTransactionRepository;
import com.amsidh.mvc.account.repository.BankAccountRepository;
import com.amsidh.mvc.account.repository.CustomerKycRepository;
import com.amsidh.mvc.account.security.SecurityContextHelper;
import com.amsidh.mvc.account.service.AccountService;
import com.amsidh.mvc.account.service.AccountTypePolicySubService;
import com.amsidh.mvc.account.util.PiiMaskingUtil;
import lombok.extern.slf4j.Slf4j;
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
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Core account and KYC domain orchestrator delegating product rules to Savings/Current sub-services.
 */
@Service
@Slf4j
public class AccountServiceImpl implements AccountService {

    private static final String DEFAULT_CURRENCY = "INR";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final BankAccountRepository accountRepository;
    private final CustomerKycRepository kycRepository;
    private final AccountTransactionRepository transactionRepository;
    private final AccountEventProducer eventProducer;
    private final Executor tracedAsyncExecutor;
    private final Map<AccountType, AccountTypePolicySubService> policySubServices;

    public AccountServiceImpl(
            BankAccountRepository accountRepository,
            CustomerKycRepository kycRepository,
            AccountTransactionRepository transactionRepository,
            AccountEventProducer eventProducer,
            @Qualifier("tracedAsyncExecutor") Executor tracedAsyncExecutor,
            List<AccountTypePolicySubService> subServices) {
        this.accountRepository = accountRepository;
        this.kycRepository = kycRepository;
        this.transactionRepository = transactionRepository;
        this.eventProducer = eventProducer;
        this.tracedAsyncExecutor = tracedAsyncExecutor;
        this.policySubServices = subServices.stream()
                .collect(Collectors.toUnmodifiableMap(AccountTypePolicySubService::supportedType, Function.identity()));
    }

    @Override
    @Transactional
    public AccountSummaryResponse createAccount(CreateAccountRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String normalizedPan = request.panNumber().trim().toUpperCase(Locale.ROOT);

        validateUniqueIdentity(normalizedPan, normalizedEmail);

        AccountTypePolicySubService policy = resolvePolicy(request.accountType());
        BigDecimal openingBalance = request.initialDeposit().setScale(2, RoundingMode.HALF_UP);
        policy.validateOpeningDeposit(openingBalance);

        Instant now = Instant.now();
        String accountNumber = generateAccountNumber();
        String customerId = "CUST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

        BankAccount account = BankAccount.builder()
                .accountNumber(accountNumber)
                .accountType(request.accountType())
                .status(AccountStatus.ACTIVE)
                .balance(openingBalance)
                .minimumBalance(policy.minimumBalance())
                .overdraftLimit(policy.defaultOverdraftLimit())
                .currency(DEFAULT_CURRENCY)
                .lastActivityAt(now)
                .build();

        CustomerKyc kyc = CustomerKyc.builder()
                .customerId(customerId)
                .fullName(request.fullName().trim())
                .email(normalizedEmail)
                .phone(request.phone().trim())
                .dateOfBirth(request.dateOfBirth())
                .panNumber(normalizedPan)
                .aadhaarNumber(request.aadhaarNumber().trim())
                .address(request.address().trim())
                .kycStatus(KycStatus.PENDING)
                .build();
        account.attachKyc(kyc);

        BankAccount saved = accountRepository.save(account);
        List<AccountTransactionResponse> initialTxns = recordOpeningTransactionIfPositive(saved, openingBalance, now);

        log.info("Created {} account={} customerId={} email={} pan={} phone={}",
                saved.getAccountType(),
                PiiMaskingUtil.maskAccountOrCard(saved.getAccountNumber()),
                customerId,
                PiiMaskingUtil.maskEmail(normalizedEmail),
                PiiMaskingUtil.maskPan(normalizedPan),
                PiiMaskingUtil.maskPhone(request.phone()));

        eventProducer.publishAccountEvent("ACCOUNT_CREATED", saved);
        return toSummaryResponse(saved, initialTxns);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {"accountDetails", "accountValidation"}, key = "#accountNumber")
    public AccountSummaryResponse updateKyc(String accountNumber, UpdateKycRequest request) {
        BankAccount account = findAccountWithKycForUpdateOrThrow(accountNumber);
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        if (kycRepository.existsByEmailIgnoreCaseAndBankAccountAccountNumberNot(normalizedEmail, accountNumber)) {
            throw new DuplicateRequestException(
                    "ERR_DUPLICATE_ACCOUNT_KYC",
                    "Email address is already associated with another customer account",
                    "Provide a unique customer email address."
            );
        }

        CustomerKyc kyc = account.getCustomerKyc();
        kyc.setEmail(normalizedEmail);
        kyc.setPhone(request.phone().trim());
        kyc.setAddress(request.address().trim());
        kyc.setKycStatus(request.kycStatus());
        if (request.kycStatus() == KycStatus.VERIFIED) {
            kyc.setKycVerifiedAt(Instant.now());
        } else {
            kyc.setKycVerifiedAt(null);
        }

        BankAccount saved = accountRepository.save(account);
        log.info("Updated KYC for account={} status={} email={} phone={}",
                PiiMaskingUtil.maskAccountOrCard(accountNumber),
                request.kycStatus(),
                PiiMaskingUtil.maskEmail(normalizedEmail),
                PiiMaskingUtil.maskPhone(request.phone()));

        eventProducer.publishAccountEvent("KYC_UPDATED", saved);
        return toSummaryResponse(saved, null);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {"accountDetails", "accountValidation"}, key = "#accountNumber")
    public AccountTransactionResponse processTransaction(String accountNumber, AccountTransactionRequest request) {
        if (StringUtils.hasText(request.transactionRef())
                && transactionRepository.existsByTransactionRef(request.transactionRef().trim())) {
            throw new DuplicateRequestException(
                    "ERR_DUPLICATE_TRANSACTION",
                    "Duplicate transaction reference: " + request.transactionRef(),
                    "Use a unique transactionRef for idempotent transaction submission."
            );
        }

        BankAccount account = findAccountWithKycForUpdateOrThrow(accountNumber);
        SecurityContextHelper.assertOwnerOrStaff(account.getCustomerKyc().getCustomerId());
        ensureAccountOperational(account);

        AccountTypePolicySubService policy = resolvePolicy(account.getAccountType());
        BigDecimal scaledAmount = request.amount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal newBalance = policy.calculateNewBalance(account, request.txnType(), scaledAmount);

        Instant now = Instant.now();
        account.setBalance(newBalance);
        account.setLastActivityAt(now);
        accountRepository.save(account);

        String txnRef = StringUtils.hasText(request.transactionRef())
                ? request.transactionRef().trim()
                : "TXN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(Locale.ROOT);
        TransactionChannel channel = request.channel() != null ? request.channel() : TransactionChannel.API;

        AccountTransaction savedTxn = transactionRepository.save(AccountTransaction.builder()
                .transactionRef(txnRef)
                .accountNumber(accountNumber)
                .txnType(request.txnType())
                .amount(scaledAmount)
                .balanceAfter(newBalance)
                .channel(channel)
                .description(request.description().trim())
                .txnTimestamp(now)
                .build());

        log.info("Processed {} txnRef={} account={} amount={} channel={}",
                request.txnType(), txnRef, PiiMaskingUtil.maskAccountOrCard(accountNumber), scaledAmount, channel);
        return toTransactionResponse(savedTxn);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {"accountDetails", "accountValidation"}, key = "#accountNumber")
    public AccountSummaryResponse updateDormancyStatus(String accountNumber, DormancyUpdateRequest request) {
        BankAccount account = findAccountWithKycForUpdateOrThrow(accountNumber);

        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_KYC_OR_STATE_TRANSITION",
                    "Closed account cannot change status",
                    "Open a new bank account instead of modifying a CLOSED account."
            );
        }

        if (request.targetStatus() == AccountStatus.ACTIVE
                && account.getCustomerKyc().getKycStatus() != KycStatus.VERIFIED) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_KYC_OR_STATE_TRANSITION",
                    "Account reactivation to ACTIVE requires VERIFIED KYC status",
                    "Complete KYC verification via PUT /api/v1/accounts/{accountNumber}/kyc before reactivating."
            );
        }

        account.setStatus(request.targetStatus());
        if (request.targetStatus() == AccountStatus.ACTIVE) {
            account.setDormantReason(null);
            account.setLastActivityAt(Instant.now());
        } else {
            account.setDormantReason(StringUtils.hasText(request.reason())
                    ? request.reason().trim()
                    : "Status changed to " + request.targetStatus());
        }

        BankAccount saved = accountRepository.save(account);
        log.info("Updated account status account={} newStatus={}",
                PiiMaskingUtil.maskAccountOrCard(accountNumber), request.targetStatus());

        eventProducer.publishAccountEvent("ACCOUNT_STATUS_CHANGED", saved);
        return toSummaryResponse(saved, null);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {"accountDetails", "accountValidation"}, allEntries = true)
    public DormancySweepResponse sweepDormantAccounts(int inactiveDays) {
        if (inactiveDays < 1) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_KYC_OR_STATE_TRANSITION",
                    "inactiveDays must be at least 1",
                    "Provide a positive inactiveDays query parameter (for example 180)."
            );
        }

        Instant cutoff = Instant.now().minus(inactiveDays, ChronoUnit.DAYS);
        List<BankAccount> staleAccounts =
                accountRepository.findByStatusAndLastActivityAtBefore(AccountStatus.ACTIVE, cutoff);

        String reason = "Inactive for more than " + inactiveDays + " days";
        List<String> affectedNumbers = staleAccounts.stream()
                .map(account -> {
                    account.setStatus(AccountStatus.DORMANT);
                    account.setDormantReason(reason);
                    return account;
                })
                .map(accountRepository::save)
                .peek(saved -> eventProducer.publishAccountEvent("ACCOUNT_STATUS_CHANGED", saved))
                .map(BankAccount::getAccountNumber)
                .toList();

        log.info("Completed dormancy sweep inactiveDays={} sweptCount={}", inactiveDays, affectedNumbers.size());
        return new DormancySweepResponse(affectedNumbers.size(), inactiveDays, cutoff, affectedNumbers);
    }

    @Override
    @Cacheable(cacheNames = "accountDetails", key = "#accountNumber")
    public AccountSummaryResponse getAccountDetails(String accountNumber) {
        CompletableFuture<BankAccount> accountFuture = CompletableFuture.supplyAsync(
                () -> findAccountWithKycOrThrow(accountNumber),
                tracedAsyncExecutor
        );
        CompletableFuture<List<AccountTransactionResponse>> txnsFuture = CompletableFuture.supplyAsync(
                () -> transactionRepository.findTop10ByAccountNumberOrderByTxnTimestampDesc(accountNumber)
                        .stream()
                        .map(this::toTransactionResponse)
                        .toList(),
                tracedAsyncExecutor
        );

        BankAccount account = unwrapAsyncLookup(accountFuture);
        List<AccountTransactionResponse> recentTxns = txnsFuture.join();
        return toSummaryResponse(account, recentTxns);
    }

    @Override
    public PageResponse<AccountSummaryResponse> listAccounts(AccountStatus status, Pageable pageable) {
        Page<BankAccount> page;
        if (SecurityContextHelper.isPrivilegedStaffOrService()) {
            page = status == null
                    ? accountRepository.findAllBy(pageable)
                    : accountRepository.findByStatus(status, pageable);
        } else {
            String customerId = SecurityContextHelper.currentCustomerIdOrThrow();
            page = status == null
                    ? accountRepository.findByCustomerKycCustomerId(customerId, pageable)
                    : accountRepository.findByCustomerKycCustomerIdAndStatus(customerId, status, pageable);
        }

        List<AccountSummaryResponse> items = page.getContent().stream()
                .map(account -> toSummaryResponse(account, null))
                .toList();

        return new PageResponse<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }

    @Override
    @Cacheable(cacheNames = "accountValidation", key = "#accountNumber")
    public AccountValidationResponse validateAccount(String accountNumber) {
        BankAccount account = findAccountWithKycOrThrow(accountNumber);
        CustomerKyc kyc = account.getCustomerKyc();
        boolean eligible = account.getStatus() == AccountStatus.ACTIVE
                && kyc.getKycStatus() == KycStatus.VERIFIED;

        return new AccountValidationResponse(
                account.getAccountNumber(),
                kyc.getCustomerId(),
                kyc.getFullName(),
                account.getAccountType(),
                account.getStatus(),
                kyc.getKycStatus(),
                account.getBalance(),
                account.getOverdraftLimit(),
                eligible,
                eligible
        );
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = {"accountDetails", "accountValidation"}, key = "#accountNumber")
    public void recordActivity(String accountNumber) {
        Instant now = Instant.now();
        int updated = accountRepository.refreshLastActivityAt(accountNumber, now);
        if (updated == 0 && !accountRepository.existsByAccountNumber(accountNumber)) {
            throw new ResourceNotFoundException(
                    "ERR_ACCOUNT_NOT_FOUND",
                    "Account not found for accountNumber=" + PiiMaskingUtil.maskAccountOrCard(accountNumber),
                    "Verify the accountNumber and retry."
            );
        }
        log.info("Refreshed lastActivityAt for account={}", PiiMaskingUtil.maskAccountOrCard(accountNumber));
    }

    private void validateUniqueIdentity(String panNumber, String email) {
        if (kycRepository.existsByPanNumberIgnoreCase(panNumber)) {
            throw new DuplicateRequestException(
                    "ERR_DUPLICATE_ACCOUNT_KYC",
                    "An account with this PAN number already exists",
                    "Verify customer identity or retrieve the existing account."
            );
        }
        if (kycRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateRequestException(
                    "ERR_DUPLICATE_ACCOUNT_KYC",
                    "An account with this email address already exists",
                    "Use a unique customer email address."
            );
        }
    }

    private AccountTypePolicySubService resolvePolicy(AccountType accountType) {
        AccountTypePolicySubService policy = policySubServices.get(accountType);
        if (policy == null) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_INVALID_KYC_OR_STATE_TRANSITION",
                    "Unsupported account type: " + accountType,
                    "Supported account types are SAVINGS and CURRENT."
            );
        }
        return policy;
    }

    private void ensureAccountOperational(BankAccount account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_ACCOUNT_DORMANT_OR_INACTIVE",
                    "Transactions are rejected because account is in " + account.getStatus() + " state",
                    "Ensure account is ACTIVE and KYC is VERIFIED before transacting."
            );
        }
    }

    private BankAccount findAccountWithKycOrThrow(String accountNumber) {
        return accountRepository.findWithKycByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ERR_ACCOUNT_NOT_FOUND",
                        "Account not found for accountNumber=" + PiiMaskingUtil.maskAccountOrCard(accountNumber),
                        "Verify the accountNumber and retry."
                ));
    }

    private BankAccount findAccountWithKycForUpdateOrThrow(String accountNumber) {
        return accountRepository.findWithKycForUpdateByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ERR_ACCOUNT_NOT_FOUND",
                        "Account not found for accountNumber=" + PiiMaskingUtil.maskAccountOrCard(accountNumber),
                        "Verify the accountNumber and retry."
                ));
    }

    private List<AccountTransactionResponse> recordOpeningTransactionIfPositive(
            BankAccount account, BigDecimal openingBalance, Instant now) {
        if (openingBalance.compareTo(BigDecimal.ZERO) <= 0) {
            return List.of();
        }
        String txnRef = "TXN-OPEN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        AccountTransaction savedTxn = transactionRepository.save(AccountTransaction.builder()
                .transactionRef(txnRef)
                .accountNumber(account.getAccountNumber())
                .txnType(TransactionType.CREDIT)
                .amount(openingBalance)
                .balanceAfter(openingBalance)
                .channel(TransactionChannel.API)
                .description("Initial opening deposit")
                .txnTimestamp(now)
                .build());
        return List.of(toTransactionResponse(savedTxn));
    }

    private BankAccount unwrapAsyncLookup(CompletableFuture<BankAccount> future) {
        try {
            return future.join();
        } catch (java.util.concurrent.CompletionException ex) {
            if (ex.getCause() instanceof RuntimeException runtimeEx) {
                throw runtimeEx;
            }
            throw ex;
        }
    }

    private String generateAccountNumber() {
        long suffix = 100_000_000_000L + (Math.abs(SECURE_RANDOM.nextLong()) % 900_000_000_000L);
        return "ACC" + suffix;
    }

    private AccountSummaryResponse toSummaryResponse(BankAccount account, List<AccountTransactionResponse> recentTxns) {
        CustomerKyc kyc = account.getCustomerKyc();
        return AccountSummaryResponse.builder()
                .accountNumber(account.getAccountNumber())
                .accountType(account.getAccountType())
                .status(account.getStatus())
                .balance(account.getBalance())
                .minimumBalance(account.getMinimumBalance())
                .overdraftLimit(account.getOverdraftLimit())
                .currency(account.getCurrency())
                .lastActivityAt(account.getLastActivityAt())
                .dormantReason(account.getDormantReason())
                .customerId(kyc.getCustomerId())
                .fullName(kyc.getFullName())
                .maskedEmail(PiiMaskingUtil.maskEmail(kyc.getEmail()))
                .maskedPhone(PiiMaskingUtil.maskPhone(kyc.getPhone()))
                .maskedPan(PiiMaskingUtil.maskPan(kyc.getPanNumber()))
                .maskedAadhaar(PiiMaskingUtil.maskAadhaar(kyc.getAadhaarNumber()))
                .kycStatus(kyc.getKycStatus())
                .kycVerifiedAt(kyc.getKycVerifiedAt())
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .recentTransactions(recentTxns)
                .build();
    }

    private AccountTransactionResponse toTransactionResponse(AccountTransaction txn) {
        return new AccountTransactionResponse(
                txn.getTransactionRef(),
                txn.getAccountNumber(),
                txn.getTxnType(),
                txn.getAmount(),
                txn.getBalanceAfter(),
                txn.getChannel(),
                txn.getDescription(),
                txn.getTxnTimestamp()
        );
    }
}
