package com.amsidh.mvc.card.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Inbound Kafka event consumed from {@code account.events.v1}.
 */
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
