package com.amsidh.mvc.card.messaging;

import com.amsidh.mvc.card.entity.OutboxEvent;
import com.amsidh.mvc.card.repository.OutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Relays pending transactional outbox records to Kafka and updates publication state.
 */
@Component
@Slf4j
public class OutboxRelayScheduler {

    private static final int MAX_RETRIES = 10;

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> outboxKafkaTemplate;
    private final TransactionTemplate requiresNewTx;

    @Value("${app.outbox.enabled:true}")
    private boolean outboxEnabled;

    public OutboxRelayScheduler(
            OutboxEventRepository outboxEventRepository,
            @Qualifier("rawStringKafkaTemplate") KafkaTemplate<String, String> outboxKafkaTemplate,
            PlatformTransactionManager transactionManager) {
        this.outboxEventRepository = outboxEventRepository;
        this.outboxKafkaTemplate = outboxKafkaTemplate;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:5000}")
    public void relayPendingEvents() {
        if (!outboxEnabled) {
            return;
        }
        Instant cutoff = Instant.now().minus(2, ChronoUnit.SECONDS);
        List<OutboxEvent> pending = outboxEventRepository
                .findTop50ByStatusAndCreatedAtBeforeOrderByIdAsc("PENDING", cutoff);
        for (OutboxEvent event : pending) {
            dispatchOutboxRecord(event);
        }
    }

    public void dispatchOutboxRecord(OutboxEvent event) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(event.getTopic(), event.getEventKey(), event.getPayload());
        if (StringUtils.hasText(event.getCorrelationId())) {
            record.headers().add(new RecordHeader("X-Correlation-Id",
                    event.getCorrelationId().getBytes(StandardCharsets.UTF_8)));
        }
        outboxKafkaTemplate.send(record).whenComplete((result, ex) -> {
            if (ex != null) {
                log.warn("Outbox relay failed eventId={} topic={}: {}",
                        event.getEventId(), event.getTopic(), ex.getMessage());
                requiresNewTx.executeWithoutResult(status ->
                        outboxEventRepository.recordRetryFailure(event.getEventId(), MAX_RETRIES));
            } else {
                requiresNewTx.executeWithoutResult(status ->
                        outboxEventRepository.markPublished(event.getEventId(), Instant.now()));
            }
        });
    }
}
