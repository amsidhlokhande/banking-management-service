package com.amsidh.mvc.card.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Persistent representation of a Debit or Credit card without storing raw PAN or PIN.
 */
@Entity
@Table(
        name = "bank_cards",
        indexes = {
                @Index(name = "idx_bank_cards_account_number", columnList = "account_number"),
                @Index(name = "idx_bank_cards_customer_id", columnList = "customer_id"),
                @Index(name = "idx_bank_cards_card_hash", columnList = "card_hash", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BankCard extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "card_number_masked", nullable = false, length = 32)
    private String cardNumberMasked;

    @Column(name = "card_last4", nullable = false, length = 4)
    private String cardLast4;

    @Column(name = "card_hash", nullable = false, unique = true, length = 64)
    private String cardHash;

    @Column(name = "account_number", nullable = false, length = 32)
    private String accountNumber;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "card_type", nullable = false, length = 16)
    private CardType cardType;

    @Enumerated(EnumType.STRING)
    @Column(name = "card_network", nullable = false, length = 16)
    private CardNetwork cardNetwork;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private CardStatus status;

    @Column(name = "pin_hash", length = 64)
    private String pinHash;

    @Column(name = "expiry_month", nullable = false)
    private Integer expiryMonth;

    @Column(name = "expiry_year", nullable = false)
    private Integer expiryYear;

    @Column(name = "daily_limit", nullable = false, precision = 19, scale = 2)
    private BigDecimal dailyLimit;

    @Column(name = "credit_limit", nullable = false, precision = 19, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "available_credit", nullable = false, precision = 19, scale = 2)
    private BigDecimal availableCredit;

    @Column(name = "daily_spent_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal dailySpentAmount;

    @Column(name = "last_spend_date")
    private LocalDate lastSpendDate;

    @Column(name = "pin_set", nullable = false)
    private boolean pinSet;
}
