package com.amsidh.mvc.card.dto;

import com.amsidh.mvc.card.entity.CardStatus;
import com.amsidh.mvc.card.entity.CardType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Outbound Kafka event published to {@code card.events.v1}.
 */
public record CardDomainEvent(
        String eventId,
        String eventType,
        Long cardId,
        CardType cardType,
        String accountNumber,
        String customerId,
        CardStatus cardStatus,
        BigDecimal amount,
        String merchantName,
        Instant occurredAt,
        String correlationId
) {
}
