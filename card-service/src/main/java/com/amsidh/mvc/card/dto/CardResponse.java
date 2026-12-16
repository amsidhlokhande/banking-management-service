package com.amsidh.mvc.card.dto;

import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardNetwork;
import com.amsidh.mvc.card.entity.CardStatus;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.util.PiiMaskingUtil;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Masked card summary DTO; never exposes raw PAN or PIN hash.
 */
public record CardResponse(
        Long id,
        String cardNumberMasked,
        String cardLast4,
        String accountNumberMasked,
        String customerId,
        CardType cardType,
        CardNetwork cardNetwork,
        CardStatus status,
        Integer expiryMonth,
        Integer expiryYear,
        BigDecimal dailyLimit,
        BigDecimal creditLimit,
        BigDecimal availableCredit,
        BigDecimal dailySpentAmount,
        LocalDate lastSpendDate,
        boolean pinSet,
        Instant createdAt,
        Instant updatedAt
) {
    public static CardResponse from(BankCard card) {
        return new CardResponse(
                card.getId(),
                card.getCardNumberMasked(),
                card.getCardLast4(),
                PiiMaskingUtil.maskAccountOrCard(card.getAccountNumber()),
                card.getCustomerId(),
                card.getCardType(),
                card.getCardNetwork(),
                card.getStatus(),
                card.getExpiryMonth(),
                card.getExpiryYear(),
                card.getDailyLimit(),
                card.getCreditLimit(),
                card.getAvailableCredit(),
                card.getDailySpentAmount(),
                card.getLastSpendDate(),
                card.isPinSet(),
                card.getCreatedAt(),
                card.getUpdatedAt()
        );
    }
}
