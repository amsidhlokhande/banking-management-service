package com.amsidh.mvc.card.service.impl;

import com.amsidh.mvc.card.dto.AccountValidationDto;
import com.amsidh.mvc.card.dto.IssueCardRequest;
import com.amsidh.mvc.card.dto.UpdateCardLimitsRequest;
import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.exception.BusinessValidationException;
import com.amsidh.mvc.card.service.CardProductSubService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Product sub-service governing CREDIT cards with revolving credit lines and available credit tracking.
 */
@Service
public class CreditCardSubService implements CardProductSubService {

    public static final BigDecimal DEFAULT_DAILY_LIMIT = new BigDecimal("100000.00");
    public static final BigDecimal MAX_DAILY_LIMIT = new BigDecimal("300000.00");
    public static final BigDecimal DEFAULT_CREDIT_LIMIT = new BigDecimal("200000.00");
    public static final BigDecimal MAX_CREDIT_LIMIT = new BigDecimal("1000000.00");
    private static final BigDecimal ZERO_AMOUNT = new BigDecimal("0.00");

    @Override
    public CardType supportedType() {
        return CardType.CREDIT;
    }

    @Override
    public void initializeCardLimits(BankCard card, IssueCardRequest request) {
        BigDecimal dailyLimit = request.requestedDailyLimit() != null
                ? request.requestedDailyLimit().setScale(2, RoundingMode.HALF_UP)
                : DEFAULT_DAILY_LIMIT;
        BigDecimal creditLimit = request.requestedCreditLimit() != null
                ? request.requestedCreditLimit().setScale(2, RoundingMode.HALF_UP)
                : DEFAULT_CREDIT_LIMIT;

        validateLimitCaps(dailyLimit, creditLimit);

        card.setDailyLimit(dailyLimit);
        card.setCreditLimit(creditLimit);
        card.setAvailableCredit(creditLimit);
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
                    "Credit card daily spend limit exceeded",
                    "Lower the transaction amount or raise dailyLimit up to " + MAX_DAILY_LIMIT);
        }

        if (card.getAvailableCredit().compareTo(normalizedAmount) < 0) {
            throw new BusinessValidationException(
                    "ERR_CARD_LIMIT_EXCEEDED",
                    "Insufficient available credit on card",
                    "Reduce transaction amount or increase creditLimit within cap " + MAX_CREDIT_LIMIT);
        }

        card.setDailySpentAmount(projectedDailySpent);
        card.setLastSpendDate(today);
        card.setAvailableCredit(card.getAvailableCredit().subtract(normalizedAmount).setScale(2, RoundingMode.HALF_UP));
    }

    @Override
    public void updateLimits(BankCard card, UpdateCardLimitsRequest request) {
        BigDecimal newDailyLimit = request.dailyLimit().setScale(2, RoundingMode.HALF_UP);
        BigDecimal newCreditLimit = request.creditLimit() != null
                ? request.creditLimit().setScale(2, RoundingMode.HALF_UP)
                : card.getCreditLimit();

        validateLimitCaps(newDailyLimit, newCreditLimit);

        BigDecimal utilizedCredit = card.getCreditLimit().subtract(card.getAvailableCredit());
        if (newCreditLimit.compareTo(utilizedCredit) < 0) {
            throw new BusinessValidationException(
                    "ERR_CARD_LIMIT_EXCEEDED",
                    "New credit limit cannot be lower than currently utilized credit " + utilizedCredit,
                    "Choose a creditLimit >= " + utilizedCredit);
        }

        card.setDailyLimit(newDailyLimit);
        card.setCreditLimit(newCreditLimit);
        card.setAvailableCredit(newCreditLimit.subtract(utilizedCredit).setScale(2, RoundingMode.HALF_UP));
    }

    private void validateLimitCaps(BigDecimal dailyLimit, BigDecimal creditLimit) {
        if (dailyLimit.compareTo(MAX_DAILY_LIMIT) > 0) {
            throw new BusinessValidationException(
                    "ERR_CARD_LIMIT_EXCEEDED",
                    "Requested daily limit exceeds CREDIT maximum cap of " + MAX_DAILY_LIMIT,
                    "Choose a dailyLimit <= " + MAX_DAILY_LIMIT);
        }
        if (creditLimit.compareTo(MAX_CREDIT_LIMIT) > 0) {
            throw new BusinessValidationException(
                    "ERR_CARD_LIMIT_EXCEEDED",
                    "Requested credit limit exceeds CREDIT maximum cap of " + MAX_CREDIT_LIMIT,
                    "Choose a creditLimit <= " + MAX_CREDIT_LIMIT);
        }
        if (dailyLimit.compareTo(creditLimit) > 0) {
            throw new BusinessValidationException(
                    "ERR_CARD_LIMIT_EXCEEDED",
                    "Daily spend limit cannot exceed total credit limit",
                    "Ensure dailyLimit <= creditLimit.");
        }
    }
}
