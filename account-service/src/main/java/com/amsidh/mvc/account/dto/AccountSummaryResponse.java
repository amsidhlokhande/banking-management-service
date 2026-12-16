package com.amsidh.mvc.account.dto;

import com.amsidh.mvc.account.entity.AccountStatus;
import com.amsidh.mvc.account.entity.AccountType;
import com.amsidh.mvc.account.entity.KycStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Account and masked KYC summary returned by Account APIs.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AccountSummaryResponse {
    String accountNumber;
    AccountType accountType;
    AccountStatus status;
    BigDecimal balance;
    BigDecimal minimumBalance;
    BigDecimal overdraftLimit;
    String currency;
    Instant lastActivityAt;
    String dormantReason;
    String customerId;
    String fullName;
    String maskedEmail;
    String maskedPhone;
    String maskedPan;
    String maskedAadhaar;
    KycStatus kycStatus;
    Instant kycVerifiedAt;
    Instant createdAt;
    Instant updatedAt;
    List<AccountTransactionResponse> recentTransactions;
}
