package com.amsidh.mvc.card.messaging;

import com.amsidh.mvc.card.dto.CardDomainEvent;
import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.OutboxEvent;
import com.amsidh.mvc.card.repository.OutboxEventRepository;
import com.amsidh.mvc.card.util.PiiMaskingUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

/**
 * Publishes card lifecycle and authorization domain events to {@code card.events.v1}
 * with Transactional Outbox durability.
 */
@Component
@Slf4j
public class CardEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxRelayScheduler outboxRelayScheduler;

    @Value("${app.kafka.topics.card-events:card.events.v1}")
    private String cardEventsTopic;

    public CardEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this(kafkaTemplate, null, null, null);
    }

    @Autowired
    public CardEventProducer(
            KafkaTemplate<String, Object> kafkaTemplate,
            ObjectMapper objectMapper,
            OutboxEventRepository outboxEventRepository,
            OutboxRelayScheduler outboxRelayScheduler) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.outboxEventRepository = outboxEventRepository;
        this.outboxRelayScheduler = outboxRelayScheduler;
    }

    public void publishCardEvent(String eventType, BankCard card, BigDecimal amount, String merchantName) {
        String correlationId = MDC.get("correlationId");
        String eventId = UUID.randomUUID().toString();
        CardDomainEvent event = new CardDomainEvent(
                eventId,
                eventType,
                card.getId(),
                card.getCardType(),
                card.getAccountNumber(),
                card.getCustomerId(),
                card.getStatus(),
                amount,
                merchantName,
                Instant.now(),
                correlationId
        );

        log.info("Publishing Kafka event eventType={} cardId={} account={} topic={}",
                eventType, card.getId(), PiiMaskingUtil.maskAccountOrCard(card.getAccountNumber()), cardEventsTopic);

        if (outboxEventRepository != null
                && objectMapper != null
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            try {
                String payload = objectMapper.writeValueAsString(event);
                OutboxEvent savedOutbox = outboxEventRepository.save(OutboxEvent.builder()
                        .eventId(eventId)
                        .topic(cardEventsTopic)
                        .eventKey(card.getAccountNumber())
                        .eventType(eventType)
                        .payload(payload)
                        .correlationId(correlationId)
                        .status("PENDING")
                        .retryCount(0)
                        .createdAt(Instant.now())
                        .build());

                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        if (outboxRelayScheduler != null) {
                            outboxRelayScheduler.dispatchOutboxRecord(savedOutbox);
                        }
                    }
                });
                return;
            } catch (JsonProcessingException ex) {
                log.error("Failed to serialize CardDomainEvent eventType={} cardId={}", eventType, card.getId(), ex);
            }
        }

        ProducerRecord<String, Object> record = new ProducerRecord<>(cardEventsTopic, card.getAccountNumber(), event);
        if (StringUtils.hasText(correlationId)) {
            record.headers().add(new RecordHeader("X-Correlation-Id", correlationId.getBytes(StandardCharsets.UTF_8)));
        }

        kafkaTemplate.send(record)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish Kafka event eventType={} cardId={}: {}",
                                eventType, card.getId(), ex.getMessage(), ex);
                    }
                });
    }
}
