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
 * Persistent repayment record for EMI and foreclosure settlements.
 */
@Entity
@Table(
        name = "loan_repayment",
        indexes = {
                @Index(name = "idx_repayment_ref", columnList = "repayment_ref", unique = true),
                @Index(name = "idx_repayment_loan_number", columnList = "loan_number")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoanRepayment extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "repayment_ref", nullable = false, unique = true, length = 48)
    private String repaymentRef;

    @Column(name = "loan_number", nullable = false, length = 40)
    private String loanNumber;

    @Column(name = "installment_number", nullable = false)
    private Integer installmentNumber;

    @Column(name = "amount_paid", nullable = false, precision = 19, scale = 2)
    private BigDecimal amountPaid;

    @Column(name = "principal_component", nullable = false, precision = 19, scale = 2)
    private BigDecimal principalComponent;

    @Column(name = "interest_component", nullable = false, precision = 19, scale = 2)
    private BigDecimal interestComponent;

    @Enumerated(EnumType.STRING)
    @Column(name = "repayment_type", nullable = false, length = 20)
    private RepaymentType repaymentType;

    @Column(name = "paid_at", nullable = false)
    private Instant paidAt;
}
