package com.amsidh.mvc.account.messaging;

import com.amsidh.mvc.account.dto.AccountDomainEvent;
import com.amsidh.mvc.account.entity.BankAccount;
import com.amsidh.mvc.account.entity.OutboxEvent;
import com.amsidh.mvc.account.repository.OutboxEventRepository;
import com.amsidh.mvc.account.util.PiiMaskingUtil;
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

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

/**
 * Publishes decoupled JSON domain events to account.events.v1 with Transactional Outbox durability.
 */
@Component
@Slf4j
public class AccountEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxRelayScheduler outboxRelayScheduler;

    @Value("${app.kafka.topics.account-events:account.events.v1}")
    private String accountEventsTopic;

    public AccountEventProducer(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this(kafkaTemplate, objectMapper, null, null);
    }

    @Autowired
    public AccountEventProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            OutboxEventRepository outboxEventRepository,
            OutboxRelayScheduler outboxRelayScheduler) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.outboxEventRepository = outboxEventRepository;
        this.outboxRelayScheduler = outboxRelayScheduler;
    }

    public void publishAccountEvent(String eventType, BankAccount account) {
        String correlationId = MDC.get("correlationId");
        if (!StringUtils.hasText(correlationId)) {
            correlationId = UUID.randomUUID().toString();
        }

        String eventId = UUID.randomUUID().toString();
        AccountDomainEvent event = new AccountDomainEvent(
                eventId,
                eventType,
                account.getAccountNumber(),
                account.getAccountType().name(),
                account.getStatus().name(),
                account.getCustomerKyc().getKycStatus().name(),
                account.getCustomerKyc().getCustomerId(),
                Instant.now(),
                correlationId
        );

        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize AccountDomainEvent eventType={} account={}",
                    eventType, PiiMaskingUtil.maskAccountOrCard(account.getAccountNumber()), ex);
            return;
        }

        if (outboxEventRepository != null && TransactionSynchronizationManager.isSynchronizationActive()) {
            OutboxEvent savedOutbox = outboxEventRepository.save(OutboxEvent.builder()
                    .eventId(eventId)
                    .topic(accountEventsTopic)
                    .eventKey(account.getAccountNumber())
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
        }

        dispatchDirect(eventType, account.getAccountNumber(), payload, correlationId);
    }

    private void dispatchDirect(String eventType, String accountNumber, String payload, String correlationId) {
        try {
            ProducerRecord<String, String> record =
                    new ProducerRecord<>(accountEventsTopic, accountNumber, payload);
            record.headers().add(new RecordHeader("X-Correlation-Id", correlationId.getBytes(StandardCharsets.UTF_8)));

            kafkaTemplate.send(record).whenComplete((result, ex) -> {
                if (ex != null) {
                    log.warn("Failed to publish Kafka eventType={} account={} topic={}: {}",
                            eventType, PiiMaskingUtil.maskAccountOrCard(accountNumber),
                            accountEventsTopic, ex.getMessage());
                } else {
                    log.info("Published Kafka eventType={} account={} topic={} partition={} offset={}",
                            eventType, PiiMaskingUtil.maskAccountOrCard(accountNumber),
                            accountEventsTopic,
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                }
            });
        } catch (RuntimeException ex) {
            log.warn("Kafka broker unavailable for eventType={} account={}: {}",
                    eventType, PiiMaskingUtil.maskAccountOrCard(accountNumber), ex.getMessage());
        }
    }
}
