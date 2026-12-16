package com.amsidh.mvc.loan.entity;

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
import java.time.Instant;

/**
 * Persistent loan application and active servicing ledger record.
 */
@Entity
@Table(
        name = "loan_application",
        indexes = {
                @Index(name = "idx_loan_number", columnList = "loan_number", unique = true),
                @Index(name = "idx_loan_account_number", columnList = "account_number"),
                @Index(name = "idx_loan_customer_id", columnList = "customer_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanApplication extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "loan_number", nullable = false, unique = true, length = 40)
    private String loanNumber;

    @Column(name = "account_number", nullable = false, length = 40)
    private String accountNumber;

    @Column(name = "customer_id", nullable = false, length = 50)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "loan_type", nullable = false, length = 20)
    private LoanType loanType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private LoanStatus status;

    @Column(name = "principal_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal principalAmount;

    @Column(name = "interest_rate_annual", nullable = false, precision = 5, scale = 2)
    private BigDecimal interestRateAnnual;

    @Column(name = "tenure_months", nullable = false)
    private Integer tenureMonths;

    @Column(name = "emi_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal emiAmount;

    @Column(name = "outstanding_principal", nullable = false, precision = 19, scale = 2)
    private BigDecimal outstandingPrincipal;

    @Column(name = "remaining_emis", nullable = false)
    private Integer remainingEmis;

    @Column(name = "processing_fee", nullable = false, precision = 19, scale = 2)
    private BigDecimal processingFee;

    @Column(name = "collateral_reference", length = 120)
    private String collateralReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_watch_status", nullable = false, length = 32)
    @Builder.Default
    private AccountWatchStatus accountWatchStatus = AccountWatchStatus.NORMAL;

    @Column(name = "disbursed_at")
    private Instant disbursedAt;

    @Column(name = "closed_at")
    private Instant closedAt;
}
