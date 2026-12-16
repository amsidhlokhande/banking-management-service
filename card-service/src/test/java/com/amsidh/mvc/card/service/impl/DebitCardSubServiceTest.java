package com.amsidh.mvc.card.service.impl;

import com.amsidh.mvc.card.dto.AccountValidationDto;
import com.amsidh.mvc.card.dto.IssueCardRequest;
import com.amsidh.mvc.card.dto.UpdateCardLimitsRequest;
import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardNetwork;
import com.amsidh.mvc.card.entity.CardStatus;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DebitCardSubServiceTest {

    private final DebitCardSubService subService = new DebitCardSubService();

    @Test
    void initializeCardLimits_setsDefaultDebitLimits() {
        BankCard card = BankCard.builder().cardType(CardType.DEBIT).status(CardStatus.INACTIVE).build();
        IssueCardRequest req = new IssueCardRequest("ACC100001", CardType.DEBIT, CardNetwork.VISA, null, null);

        subService.initializeCardLimits(card, req);

        assertThat(card.getDailyLimit()).isEqualByComparingTo("50000.00");
        assertThat(card.getCreditLimit()).isEqualByComparingTo("0.00");
        assertThat(card.getAvailableCredit()).isEqualByComparingTo("0.00");
        assertThat(card.getDailySpentAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void initializeCardLimits_rejectsCreditLimitAndExceedingDailyCap() {
        BankCard card = BankCard.builder().cardType(CardType.DEBIT).build();
        IssueCardRequest withCredit = new IssueCardRequest(
                "ACC100001", CardType.DEBIT, CardNetwork.RUPAY, null, new BigDecimal("50000.00"));
        assertThatThrownBy(() -> subService.initializeCardLimits(card, withCredit))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("credit limit");

        IssueCardRequest overDaily = new IssueCardRequest(
                "ACC100001", CardType.DEBIT, CardNetwork.VISA, new BigDecimal("150000.00"), null);
        assertThatThrownBy(() -> subService.initializeCardLimits(card, overDaily))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("maximum cap");
    }

    @Test
    void validateAndApplyAuthorization_checksBalanceAndDailySpend() {
        BankCard card = BankCard.builder()
                .cardType(CardType.DEBIT)
                .dailyLimit(new BigDecimal("50000.00"))
                .dailySpentAmount(new BigDecimal("10000.00"))
                .lastSpendDate(LocalDate.now())
                .build();
        AccountValidationDto validAccount = new AccountValidationDto(
                "ACC100001", "CUST-1", "SAVINGS", "ACTIVE", "VERIFIED",
                new BigDecimal("25000.00"), BigDecimal.ZERO, true);

        subService.validateAndApplyAuthorization(card, new BigDecimal("15000.00"), validAccount);
        assertThat(card.getDailySpentAmount()).isEqualByComparingTo("25000.00");

        AccountValidationDto lowBalance = new AccountValidationDto(
                "ACC100001", "CUST-1", "SAVINGS", "ACTIVE", "VERIFIED",
                new BigDecimal("1000.00"), BigDecimal.ZERO, true);
        assertThatThrownBy(() -> subService.validateAndApplyAuthorization(card, new BigDecimal("5000.00"), lowBalance))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("Insufficient linked account balance");
    }

    @Test
    void validateAndApplyAuthorization_resetsDailySpendOnNewDay() {
        BankCard card = BankCard.builder()
                .cardType(CardType.DEBIT)
                .dailyLimit(new BigDecimal("50000.00"))
                .dailySpentAmount(new BigDecimal("49000.00"))
                .lastSpendDate(LocalDate.now().minusDays(1))
                .build();
        AccountValidationDto validAccount = new AccountValidationDto(
                "ACC100001", "CUST-1", "SAVINGS", "ACTIVE", "VERIFIED",
                new BigDecimal("50000.00"), BigDecimal.ZERO, true);

        subService.validateAndApplyAuthorization(card, new BigDecimal("5000.00"), validAccount);

        assertThat(card.getDailySpentAmount()).isEqualByComparingTo("5000.00");
        assertThat(card.getLastSpendDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void updateLimits_updatesWithinMaxCap() {
        BankCard card = BankCard.builder().cardType(CardType.DEBIT).dailyLimit(new BigDecimal("50000.00")).build();
        subService.updateLimits(card, new UpdateCardLimitsRequest(new BigDecimal("90000.00"), null));
        assertThat(card.getDailyLimit()).isEqualByComparingTo("90000.00");
    }
}
