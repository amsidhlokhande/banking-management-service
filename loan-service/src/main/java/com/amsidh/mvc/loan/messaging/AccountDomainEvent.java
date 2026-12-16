package com.amsidh.mvc.loan.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;

import java.time.Instant;

/**
 * Inbound domain event consumed from account.events.v1 (independent JSON contract).
 */
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public record AccountDomainEvent(
        String eventId,
        String eventType,
        String accountNumber,
        String accountType,
        String accountStatus,
        String kycStatus,
        String customerId,
        Instant occurredAt,
        String correlationId
) {
}
