package com.amsidh.mvc.account.dto;

import java.time.Instant;

/**
 * Outbound JSON domain event published to account.events.v1 without Java type headers.
 */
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
