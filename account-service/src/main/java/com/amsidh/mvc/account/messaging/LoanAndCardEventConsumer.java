package com.amsidh.mvc.account.messaging;

import com.amsidh.mvc.account.dto.AccountTransactionRequest;
import com.amsidh.mvc.account.dto.CardEventPayload;
import com.amsidh.mvc.account.dto.LoanEventPayload;
import com.amsidh.mvc.account.entity.TransactionChannel;
import com.amsidh.mvc.account.entity.TransactionType;
import com.amsidh.mvc.account.exception.BaseBusinessException;
import com.amsidh.mvc.account.service.AccountService;
import com.amsidh.mvc.account.util.PiiMaskingUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * Consumes decoupled JSON events from loan.events.v1 and card.events.v1 without shared classes.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LoanAndCardEventConsumer {

    private final AccountService accountService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${app.kafka.topics.loan-events:loan.events.v1}",
            groupId = "${spring.kafka.consumer.group-id:account-service-group}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onLoanEvent(
            String rawPayload,
            @Header(value = "X-Correlation-Id", required = false) String headerCorrelationId) {
        try {
            LoanEventPayload event = objectMapper.readValue(rawPayload, LoanEventPayload.class);
            bindCorrelationId(headerCorrelationId, event.correlationId());
            log.info("Consumed loan eventType={} account={} loanNumber={}",
                    event.eventType(), PiiMaskingUtil.maskAccountOrCard(event.accountNumber()), event.loanNumber());

            if ("LOAN_DISBURSED".equalsIgnoreCase(event.eventType())) {
                accountService.processTransaction(
                        event.accountNumber(),
                        new AccountTransactionRequest(
                                TransactionType.CREDIT,
                                event.amount(),
                                TransactionChannel.LOAN_EVENT,
                                "Loan disbursement " + event.loanNumber(),
                                event.eventId()
                        )
                );
            } else if ("EMI_PAID".equalsIgnoreCase(event.eventType())) {
                accountService.recordActivity(event.accountNumber());
            } else {
                log.debug("Ignoring loan eventType={}", event.eventType());
            }
        } catch (JsonProcessingException ex) {
            log.error("Failed to parse loan event JSON payload: {}", ex.getMessage());
            throw new IllegalArgumentException("Malformed loan event payload", ex);
        } catch (BaseBusinessException ex) {
            log.warn("Skipped loan event due to business rule errorCode={}: {}", ex.getErrorCode(), ex.getMessage());
        } finally {
            MDC.remove("correlationId");
        }
    }

    @KafkaListener(
            topics = "${app.kafka.topics.card-events:card.events.v1}",
            groupId = "${spring.kafka.consumer.group-id:account-service-group}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onCardEvent(
            String rawPayload,
            @Header(value = "X-Correlation-Id", required = false) String headerCorrelationId) {
        try {
            CardEventPayload event = objectMapper.readValue(rawPayload, CardEventPayload.class);
            bindCorrelationId(headerCorrelationId, event.correlationId());
            log.info("Consumed card eventType={} cardType={} account={}",
                    event.eventType(), event.cardType(), PiiMaskingUtil.maskAccountOrCard(event.accountNumber()));

            if ("CARD_TXN_AUTHORIZED".equalsIgnoreCase(event.eventType())) {
                if ("DEBIT".equalsIgnoreCase(event.cardType())) {
                    String merchant = StringUtils.hasText(event.merchantName()) ? event.merchantName() : "POS";
                    accountService.processTransaction(
                            event.accountNumber(),
                            new AccountTransactionRequest(
                                    TransactionType.DEBIT,
                                    event.amount(),
                                    TransactionChannel.CARD_EVENT,
                                    "Debit card txn at " + merchant,
                                    event.eventId()
                            )
                    );
                } else {
                    accountService.recordActivity(event.accountNumber());
                }
            } else {
                log.debug("Ignoring card eventType={}", event.eventType());
            }
        } catch (JsonProcessingException ex) {
            log.error("Failed to parse card event JSON payload: {}", ex.getMessage());
            throw new IllegalArgumentException("Malformed card event payload", ex);
        } catch (BaseBusinessException ex) {
            log.warn("Skipped card event due to business rule errorCode={}: {}", ex.getErrorCode(), ex.getMessage());
        } finally {
            MDC.remove("correlationId");
        }
    }

    private void bindCorrelationId(String headerCorrelationId, String payloadCorrelationId) {
        String resolved = StringUtils.hasText(headerCorrelationId)
                ? headerCorrelationId
                : (StringUtils.hasText(payloadCorrelationId) ? payloadCorrelationId : UUID.randomUUID().toString());
        MDC.put("correlationId", resolved);
    }
}
