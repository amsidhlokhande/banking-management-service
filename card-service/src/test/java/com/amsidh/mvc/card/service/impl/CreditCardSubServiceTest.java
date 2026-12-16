package com.amsidh.mvc.card.service.impl;

import com.amsidh.mvc.card.dto.IssueCardRequest;
import com.amsidh.mvc.card.dto.UpdateCardLimitsRequest;
import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardNetwork;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreditCardSubServiceTest {

    private final CreditCardSubService subService = new CreditCardSubService();

    @Test
    void initializeCardLimits_setsDefaultCreditLimits() {
        BankCard card = BankCard.builder().cardType(CardType.CREDIT).build();
        IssueCardRequest req = new IssueCardRequest("ACC200001", CardType.CREDIT, CardNetwork.MASTERCARD, null, null);

        subService.initializeCardLimits(card, req);

        assertThat(card.getDailyLimit()).isEqualByComparingTo("100000.00");
        assertThat(card.getCreditLimit()).isEqualByComparingTo("200000.00");
        assertThat(card.getAvailableCredit()).isEqualByComparingTo("200000.00");
        assertThat(card.getDailySpentAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void validateAndApplyAuthorization_decrementsAvailableCredit() {
        BankCard card = BankCard.builder()
                .cardType(CardType.CREDIT)
                .dailyLimit(new BigDecimal("100000.00"))
                .creditLimit(new BigDecimal("200000.00"))
                .availableCredit(new BigDecimal("150000.00"))
                .dailySpentAmount(BigDecimal.ZERO)
                .lastSpendDate(LocalDate.now())
                .build();

        subService.validateAndApplyAuthorization(card, new BigDecimal("25000.00"), null);

        assertThat(card.getAvailableCredit()).isEqualByComparingTo("125000.00");
        assertThat(card.getDailySpentAmount()).isEqualByComparingTo("25000.00");

        assertThatThrownBy(() -> subService.validateAndApplyAuthorization(card, new BigDecimal("90000.00"), null))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("daily spend limit");
    }

    @Test
    void updateLimits_adjustsAvailableCreditProportionallyAndProtectsUtilizedCredit() {
        BankCard card = BankCard.builder()
                .cardType(CardType.CREDIT)
                .dailyLimit(new BigDecimal("100000.00"))
                .creditLimit(new BigDecimal("200000.00"))
                .availableCredit(new BigDecimal("140000.00")) // 60,000 utilized
                .build();

        subService.updateLimits(card, new UpdateCardLimitsRequest(
                new BigDecimal("150000.00"), new BigDecimal("300000.00")));
        assertThat(card.getCreditLimit()).isEqualByComparingTo("300000.00");
        assertThat(card.getAvailableCredit()).isEqualByComparingTo("240000.00");

        assertThatThrownBy(() -> subService.updateLimits(card,
                new UpdateCardLimitsRequest(new BigDecimal("40000.00"), new BigDecimal("50000.00"))))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("utilized credit");
    }
}
