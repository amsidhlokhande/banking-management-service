package com.amsidh.mvc.account.dto;

import com.amsidh.mvc.account.entity.AccountStatus;
import com.amsidh.mvc.account.entity.AccountType;
import com.amsidh.mvc.account.entity.KycStatus;

import java.math.BigDecimal;

/**
 * Inter-service account and KYC eligibility contract consumed by loan-service and card-service.
 */
public record AccountValidationResponse(
        String accountNumber,
        String customerId,
        String fullName,
        AccountType accountType,
        AccountStatus accountStatus,
        KycStatus kycStatus,
        BigDecimal balance,
        BigDecimal overdraftLimit,
        boolean eligibleForLoan,
        boolean eligibleForCard
) {
}
