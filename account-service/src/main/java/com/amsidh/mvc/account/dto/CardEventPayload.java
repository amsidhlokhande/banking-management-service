package com.amsidh.mvc.account.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Decoupled inbound event schema consumed from card.events.v1.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CardEventPayload(
        String eventId,
        String eventType,
        String accountNumber,
        String cardNumberMasked,
        String cardType,
        BigDecimal amount,
        String merchantName,
        Instant occurredAt,
        String correlationId
) {
}
