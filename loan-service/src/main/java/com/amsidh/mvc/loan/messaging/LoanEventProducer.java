package com.amsidh.mvc.loan.messaging;

import com.amsidh.mvc.loan.entity.OutboxEvent;
import com.amsidh.mvc.loan.filter.TraceabilityMdcFilter;
import com.amsidh.mvc.loan.repository.OutboxEventRepository;
import com.amsidh.mvc.loan.util.PiiMaskingUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

/**
 * Publishes loan lifecycle events to Kafka topic loan.events.v1 with Transactional Outbox durability.
 */
@Component
@Slf4j
public class LoanEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxRelayScheduler outboxRelayScheduler;

    @Value("${app.kafka.topics.loan-events:loan.events.v1}")
    private String loanEventsTopic;

    public LoanEventProducer(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this(kafkaTemplate, objectMapper, null, null);
    }

    @Autowired
    public LoanEventProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            OutboxEventRepository outboxEventRepository,
            OutboxRelayScheduler outboxRelayScheduler) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.outboxEventRepository = outboxEventRepository;
        this.outboxRelayScheduler = outboxRelayScheduler;
    }

    public void publish(LoanDomainEvent event) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize LoanDomainEvent loanNumber={}: {}",
                    event.loanNumber(), ex.getMessage());
            return;
        }

        String correlationId = StringUtils.hasText(event.correlationId())
                ? event.correlationId()
                : MDC.get("correlationId");

        if (outboxEventRepository != null && TransactionSynchronizationManager.isSynchronizationActive()) {
            String eventId = StringUtils.hasText(event.eventId()) ? event.eventId() : UUID.randomUUID().toString();
            OutboxEvent savedOutbox = outboxEventRepository.save(OutboxEvent.builder()
                    .eventId(eventId)
                    .topic(loanEventsTopic)
                    .eventKey(event.accountNumber())
                    .eventType(event.eventType())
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
        }

        ProducerRecord<String, String> record =
                new ProducerRecord<>(loanEventsTopic, event.accountNumber(), payload);
        if (StringUtils.hasText(correlationId)) {
            record.headers().add(
                    TraceabilityMdcFilter.CORRELATION_HEADER,
                    correlationId.getBytes(StandardCharsets.UTF_8)
            );
        }

        kafkaTemplate.send(record).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish Kafka event eventType={} loanNumber={} account={}: {}",
                        event.eventType(), event.loanNumber(),
                        PiiMaskingUtil.maskAccountOrCard(event.accountNumber()), ex.getMessage());
            } else {
                log.info("Published Kafka event topic={} eventType={} loanNumber={} account={}",
                        loanEventsTopic, event.eventType(), event.loanNumber(),
                        PiiMaskingUtil.maskAccountOrCard(event.accountNumber()));
            }
        });
    }
}
