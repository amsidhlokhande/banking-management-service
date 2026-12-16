package com.amsidh.mvc.account.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Decoupled inbound event schema consumed from loan.events.v1.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LoanEventPayload(
        String eventId,
        String eventType,
        String accountNumber,
        String loanNumber,
        BigDecimal amount,
        Instant occurredAt,
        String correlationId
) {
}
