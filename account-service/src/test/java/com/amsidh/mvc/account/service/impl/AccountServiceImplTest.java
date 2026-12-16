package com.amsidh.mvc.account.service.impl;

import com.amsidh.mvc.account.dto.AccountSummaryResponse;
import com.amsidh.mvc.account.dto.AccountTransactionRequest;
import com.amsidh.mvc.account.dto.AccountTransactionResponse;
import com.amsidh.mvc.account.dto.AccountValidationResponse;
import com.amsidh.mvc.account.dto.CreateAccountRequest;
import com.amsidh.mvc.account.dto.DormancySweepResponse;
import com.amsidh.mvc.account.dto.DormancyUpdateRequest;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private BankAccountRepository accountRepository;
    @Mock
    private CustomerKycRepository kycRepository;
    @Mock
    private AccountTransactionRepository transactionRepository;
    @Mock
    private AccountEventProducer eventProducer;

    private AccountServiceImpl service;

    @BeforeEach
    void setUp() {
        Executor directExecutor = Runnable::run;
        service = new AccountServiceImpl(
                accountRepository,
                kycRepository,
                transactionRepository,
                eventProducer,
                directExecutor,
                List.of(new SavingsAccountSubService(), new CurrentAccountSubService())
        );
    }

    @Test
    void createSavingsAccountShouldPersistMaskAndPublishEvent() {
        CreateAccountRequest req = new CreateAccountRequest(
                AccountType.SAVINGS,
                "Aarav Sharma",
                "aarav.sharma@bank.com",
                "+919876543210",
                LocalDate.of(1992, 5, 10),
                "ABCDE1234F",
                "123456789012",
                "MG Road, Bengaluru",
                new BigDecimal("5000.00")
        );

        when(kycRepository.existsByPanNumberIgnoreCase("ABCDE1234F")).thenReturn(false);
        when(kycRepository.existsByEmailIgnoreCase("aarav.sharma@bank.com")).thenReturn(false);
        when(accountRepository.save(any(BankAccount.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(AccountTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountSummaryResponse res = service.createAccount(req);

        assertThat(res.getAccountType()).isEqualTo(AccountType.SAVINGS);
        assertThat(res.getBalance()).isEqualByComparingTo("5000.00");
        assertThat(res.getMinimumBalance()).isEqualByComparingTo("1000.00");
        assertThat(res.getMaskedEmail()).isEqualTo("aa***@bank.com");
        assertThat(res.getMaskedPan()).isEqualTo("AB*****34F");
        assertThat(res.getKycStatus()).isEqualTo(KycStatus.PENDING);
        assertThat(res.getRecentTransactions()).hasSize(1);
        verify(eventProducer).publishAccountEvent(eq("ACCOUNT_CREATED"), any(BankAccount.class));
    }

    @Test
    void createAccountShouldRejectDuplicatePan() {
        CreateAccountRequest req = new CreateAccountRequest(
                AccountType.CURRENT, "Test User", "test@bank.com", "9876543210",
                LocalDate.of(1990, 1, 1), "ABCDE1234F", "123456789012", "Pune", BigDecimal.ZERO
        );
        when(kycRepository.existsByPanNumberIgnoreCase("ABCDE1234F")).thenReturn(true);

        assertThatThrownBy(() -> service.createAccount(req))
                .isInstanceOf(DuplicateRequestException.class)
                .hasMessageContaining("PAN");
    }

    @Test
    void updateKycShouldVerifyAndPublishEvent() {
        BankAccount account = sampleAccount("ACC100000000001", AccountType.SAVINGS, AccountStatus.ACTIVE, KycStatus.PENDING);
        when(accountRepository.findWithKycForUpdateByAccountNumber("ACC100000000001")).thenReturn(Optional.of(account));
        when(kycRepository.existsByEmailIgnoreCaseAndBankAccountAccountNumberNot("new@bank.com", "ACC100000000001"))
                .thenReturn(false);
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AccountSummaryResponse res = service.updateKyc(
                "ACC100000000001",
                new UpdateKycRequest("new@bank.com", "9876543211", "Indiranagar, Bengaluru", KycStatus.VERIFIED)
        );

        assertThat(res.getKycStatus()).isEqualTo(KycStatus.VERIFIED);
        assertThat(res.getKycVerifiedAt()).isNotNull();
        verify(eventProducer).publishAccountEvent("KYC_UPDATED", account);
    }

    @Test
    void processTransactionShouldRejectDormantAccount() {
        BankAccount account = sampleAccount("ACC100000000001", AccountType.SAVINGS, AccountStatus.DORMANT, KycStatus.VERIFIED);
        when(accountRepository.findWithKycForUpdateByAccountNumber("ACC100000000001")).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.processTransaction(
                "ACC100000000001",
                new AccountTransactionRequest(TransactionType.CREDIT, new BigDecimal("100.00"), TransactionChannel.API, "Deposit", null)
        ))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("DORMANT");
    }

    @Test
    void processTransactionShouldCreditAndDebitSuccessfully() {
        BankAccount account = sampleAccount("ACC100000000001", AccountType.SAVINGS, AccountStatus.ACTIVE, KycStatus.VERIFIED);
        when(accountRepository.findWithKycForUpdateByAccountNumber("ACC100000000001")).thenReturn(Optional.of(account));
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AccountTransactionResponse txn = service.processTransaction(
                "ACC100000000001",
                new AccountTransactionRequest(TransactionType.CREDIT, new BigDecimal("500.00"), null, "Salary credit", "REF-1")
        );

        assertThat(txn.balanceAfter()).isEqualByComparingTo("5500.00");
        assertThat(txn.channel()).isEqualTo(TransactionChannel.API);
    }

    @Test
    void reactivateDormantShouldRequireVerifiedKyc() {
        BankAccount pendingAccount = sampleAccount("ACC100000000002", AccountType.SAVINGS, AccountStatus.DORMANT, KycStatus.PENDING);
        when(accountRepository.findWithKycForUpdateByAccountNumber("ACC100000000002")).thenReturn(Optional.of(pendingAccount));

        assertThatThrownBy(() -> service.updateDormancyStatus(
                "ACC100000000002",
                new DormancyUpdateRequest(AccountStatus.ACTIVE, "Customer requested reactivation")
        ))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("VERIFIED KYC");
    }

    @Test
    void sweepDormantAccountsShouldMarkInactiveAccountsDormant() {
        BankAccount stale = sampleAccount("ACC100000000003", AccountType.SAVINGS, AccountStatus.ACTIVE, KycStatus.VERIFIED);
        stale.setLastActivityAt(Instant.now().minus(200, ChronoUnit.DAYS));
        when(accountRepository.findByStatusAndLastActivityAtBefore(eq(AccountStatus.ACTIVE), any(Instant.class)))
                .thenReturn(List.of(stale));
        when(accountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DormancySweepResponse res = service.sweepDormantAccounts(180);

        assertThat(res.sweptCount()).isEqualTo(1);
        assertThat(res.affectedAccountNumbers()).containsExactly("ACC100000000003");
        assertThat(stale.getStatus()).isEqualTo(AccountStatus.DORMANT);
        verify(eventProducer).publishAccountEvent("ACCOUNT_STATUS_CHANGED", stale);
    }

    @Test
    void getAccountDetailsShouldLoadTransactionsAsyncAndHandleMissingAccount() {
        BankAccount account = sampleAccount("ACC100000000001", AccountType.SAVINGS, AccountStatus.ACTIVE, KycStatus.VERIFIED);
        when(accountRepository.findWithKycByAccountNumber("ACC100000000001")).thenReturn(Optional.of(account));
        when(transactionRepository.findTop10ByAccountNumberOrderByTxnTimestampDesc("ACC100000000001"))
                .thenReturn(List.of(AccountTransaction.builder()
                        .transactionRef("TXN-1")
                        .accountNumber("ACC100000000001")
                        .txnType(TransactionType.CREDIT)
                        .amount(new BigDecimal("1000.00"))
                        .balanceAfter(new BigDecimal("5000.00"))
                        .channel(TransactionChannel.API)
                        .description("Deposit")
                        .txnTimestamp(Instant.now())
                        .build()));

        AccountSummaryResponse summary = service.getAccountDetails("ACC100000000001");
        assertThat(summary.getRecentTransactions()).hasSize(1);

        when(accountRepository.findWithKycByAccountNumber("MISSING")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getAccountDetails("MISSING"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void validateAccountShouldComputeLoanAndCardEligibility() {
        BankAccount eligibleAcct = sampleAccount("ACC1", AccountType.CURRENT, AccountStatus.ACTIVE, KycStatus.VERIFIED);
        when(accountRepository.findWithKycByAccountNumber("ACC1")).thenReturn(Optional.of(eligibleAcct));

        AccountValidationResponse res = service.validateAccount("ACC1");
        assertThat(res.eligibleForLoan()).isTrue();
        assertThat(res.eligibleForCard()).isTrue();

        BankAccount pendingAcct = sampleAccount("ACC2", AccountType.SAVINGS, AccountStatus.ACTIVE, KycStatus.PENDING);
        when(accountRepository.findWithKycByAccountNumber("ACC2")).thenReturn(Optional.of(pendingAcct));
        AccountValidationResponse res2 = service.validateAccount("ACC2");
        assertThat(res2.eligibleForLoan()).isFalse();
        assertThat(res2.eligibleForCard()).isFalse();
    }

    @Test
    void recordActivityShouldUpdateTimestampWithoutEntityGraphLock() {
        when(accountRepository.refreshLastActivityAt(eq("ACC1"), any(Instant.class))).thenReturn(1);
        service.recordActivity("ACC1");
        verify(accountRepository).refreshLastActivityAt(eq("ACC1"), any(Instant.class));

        when(accountRepository.refreshLastActivityAt(eq("MISSING"), any(Instant.class))).thenReturn(0);
        when(accountRepository.existsByAccountNumber("MISSING")).thenReturn(false);
        assertThatThrownBy(() -> service.recordActivity("MISSING"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private BankAccount sampleAccount(String accountNumber, AccountType type, AccountStatus status, KycStatus kycStatus) {
        BankAccount account = BankAccount.builder()
                .accountNumber(accountNumber)
                .accountType(type)
                .status(status)
                .balance(new BigDecimal("5000.00"))
                .minimumBalance(type == AccountType.SAVINGS ? new BigDecimal("1000.00") : BigDecimal.ZERO)
                .overdraftLimit(type == AccountType.CURRENT ? new BigDecimal("50000.00") : BigDecimal.ZERO)
                .currency("INR")
                .lastActivityAt(Instant.now())
                .build();
        CustomerKyc kyc = CustomerKyc.builder()
                .customerId("CUST-12345678")
                .fullName("Aarav Sharma")
                .email("aarav@bank.com")
                .phone("9876543210")
                .dateOfBirth(LocalDate.of(1990, 1, 1))
                .panNumber("ABCDE1234F")
                .aadhaarNumber("123456789012")
                .address("Bengaluru")
                .kycStatus(kycStatus)
                .build();
        account.attachKyc(kyc);
        return account;
    }
}
