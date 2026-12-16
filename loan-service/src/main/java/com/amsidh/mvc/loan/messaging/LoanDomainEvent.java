package com.amsidh.mvc.loan.messaging;

import com.amsidh.mvc.loan.entity.LoanType;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Outbound domain event published to loan.events.v1.
 */
@Builder
public record LoanDomainEvent(
        String eventId,
        String eventType,
        String loanNumber,
        String accountNumber,
        String customerId,
        LoanType loanType,
        BigDecimal amount,
        Instant occurredAt,
        String correlationId
) {
}
