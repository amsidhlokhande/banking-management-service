package com.amsidh.mvc.card.service.impl;

import com.amsidh.mvc.card.dto.AccountValidationDto;
import com.amsidh.mvc.card.dto.IssueCardRequest;
import com.amsidh.mvc.card.dto.UpdateCardLimitsRequest;
import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.exception.BusinessValidationException;
import com.amsidh.mvc.card.service.CardProductSubService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Product sub-service governing DEBIT cards linked directly to bank account balances.
 */
@Service
public class DebitCardSubService implements CardProductSubService {

    public static final BigDecimal DEFAULT_DAILY_LIMIT = new BigDecimal("50000.00");
    public static final BigDecimal MAX_DAILY_LIMIT = new BigDecimal("100000.00");
    private static final BigDecimal ZERO_AMOUNT = new BigDecimal("0.00");

    @Override
    public CardType supportedType() {
        return CardType.DEBIT;
    }

    @Override
    public void initializeCardLimits(BankCard card, IssueCardRequest request) {
        if (request.requestedCreditLimit() != null
                && request.requestedCreditLimit().compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_CARD_VALIDATION_FAILED",
                    "Debit cards cannot have a revolving credit limit",
                    "Remove requestedCreditLimit when issuing a DEBIT card.");
        }

        BigDecimal dailyLimit = request.requestedDailyLimit() != null
                ? request.requestedDailyLimit().setScale(2, RoundingMode.HALF_UP)
                : DEFAULT_DAILY_LIMIT;
        validateDailyLimitCap(dailyLimit);

        card.setDailyLimit(dailyLimit);
        card.setCreditLimit(ZERO_AMOUNT);
        card.setAvailableCredit(ZERO_AMOUNT);
        card.setDailySpentAmount(ZERO_AMOUNT);
    }

    @Override
    public void validateAndApplyAuthorization(
            BankCard card, BigDecimal amount, AccountValidationDto accountValidation) {
        BigDecimal normalizedAmount = amount.setScale(2, RoundingMode.HALF_UP);
        LocalDate today = LocalDate.now();
        BigDecimal currentDailySpent = today.equals(card.getLastSpendDate())
                ? card.getDailySpentAmount()
                : ZERO_AMOUNT;

        BigDecimal projectedDailySpent = currentDailySpent.add(normalizedAmount);
        if (projectedDailySpent.compareTo(card.getDailyLimit()) > 0) {
            throw new BusinessValidationException(
                    "ERR_CARD_LIMIT_EXCEEDED",
                    "Debit card daily spend limit exceeded",
                    "Lower the transaction amount or raise dailyLimit up to " + MAX_DAILY_LIMIT);
        }

        if (accountValidation == null || !accountValidation.eligibleForCard()) {
            throw new BusinessValidationException(
                    "ERR_ACCOUNT_INELIGIBLE",
                    "Linked bank account is not eligible for debit card spend",
                    "Verify linked account status is ACTIVE and KYC is VERIFIED.");
        }

        BigDecimal availableBalance = accountValidation.balance() != null
                ? accountValidation.balance()
                : BigDecimal.ZERO;
        if (availableBalance.compareTo(normalizedAmount) < 0) {
            throw new BusinessValidationException(
                    "ERR_CARD_LIMIT_EXCEEDED",
                    "Insufficient linked account balance for debit card authorization",
                    "Fund the linked account or lower the transaction amount.");
        }

        card.setDailySpentAmount(projectedDailySpent);
        card.setLastSpendDate(today);
    }

    @Override
    public void updateLimits(BankCard card, UpdateCardLimitsRequest request) {
        if (request.creditLimit() != null && request.creditLimit().compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_CARD_VALIDATION_FAILED",
                    "Debit cards do not support revolving credit limits",
                    "Omit creditLimit when updating a DEBIT card.");
        }

        BigDecimal newDailyLimit = request.dailyLimit().setScale(2, RoundingMode.HALF_UP);
        validateDailyLimitCap(newDailyLimit);
        card.setDailyLimit(newDailyLimit);
    }

    private void validateDailyLimitCap(BigDecimal dailyLimit) {
        if (dailyLimit.compareTo(MAX_DAILY_LIMIT) > 0) {
            throw new BusinessValidationException(
                    "ERR_CARD_LIMIT_EXCEEDED",
                    "Requested daily limit exceeds DEBIT maximum cap of " + MAX_DAILY_LIMIT,
                    "Choose a dailyLimit <= " + MAX_DAILY_LIMIT);
        }
    }
}
