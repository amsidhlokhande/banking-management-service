package com.amsidh.mvc.card.messaging;

import com.amsidh.mvc.card.dto.AccountDomainEvent;
import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardStatus;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.repository.BankCardRepository;
import com.amsidh.mvc.card.util.PiiMaskingUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Set;

/**
 * Consumes account status lifecycle events from {@code account.events.v1} and automatically
 * freezes active DEBIT cards when the linked bank account enters DORMANT, FROZEN, or CLOSED.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AccountEventConsumer {

    private static final String EVENT_ACCOUNT_STATUS_CHANGED = "ACCOUNT_STATUS_CHANGED";
    private static final Set<String> RESTRICTED_ACCOUNT_STATUSES = Set.of("DORMANT", "FROZEN", "CLOSED");

    private final ObjectMapper objectMapper;
    private final BankCardRepository bankCardRepository;
    private final CardEventProducer cardEventProducer;

    @KafkaListener(
            topics = "${app.kafka.topics.account-events:account.events.v1}",
            groupId = "${spring.kafka.consumer.group-id:card-service-group}"
    )
    @Transactional
    @CacheEvict(cacheNames = "cardDetails", allEntries = true)
    public void handleAccountEvent(String rawPayload) {
        AccountDomainEvent event = deserialize(rawPayload);
        if (event == null || !EVENT_ACCOUNT_STATUS_CHANGED.equalsIgnoreCase(event.eventType())) {
            return;
        }
        if (!StringUtils.hasText(event.accountNumber()) || !StringUtils.hasText(event.accountStatus())) {
            return;
        }
        if (!RESTRICTED_ACCOUNT_STATUSES.contains(event.accountStatus().toUpperCase())) {
            return;
        }

        boolean addedCorrelation = false;
        if (!StringUtils.hasText(MDC.get("correlationId")) && StringUtils.hasText(event.correlationId())) {
            MDC.put("correlationId", event.correlationId());
            addedCorrelation = true;
        }

        try {
            List<BankCard> activeDebitCards = bankCardRepository.findByAccountNumberAndCardTypeAndStatus(
                    event.accountNumber(), CardType.DEBIT, CardStatus.ACTIVE);

            if (activeDebitCards.isEmpty()) {
                log.info("No active DEBIT cards to freeze for account={} status={}",
                        PiiMaskingUtil.maskAccountOrCard(event.accountNumber()), event.accountStatus());
                return;
            }

            activeDebitCards.forEach(card -> card.setStatus(CardStatus.FROZEN));
            List<BankCard> savedCards = bankCardRepository.saveAll(activeDebitCards);
            savedCards.forEach(card -> cardEventProducer.publishCardEvent("CARD_STATUS_CHANGED", card, null, null));

            log.info("Auto-froze {} active DEBIT card(s) for account={} due to accountStatus={}",
                    savedCards.size(), PiiMaskingUtil.maskAccountOrCard(event.accountNumber()), event.accountStatus());
        } finally {
            if (addedCorrelation) {
                MDC.remove("correlationId");
            }
        }
    }

    private AccountDomainEvent deserialize(String rawPayload) {
        try {
            return objectMapper.readValue(rawPayload, AccountDomainEvent.class);
        } catch (JsonProcessingException ex) {
            log.error("Failed to deserialize account.events.v1 payload: {}", ex.getMessage());
            throw new IllegalArgumentException("Invalid JSON payload received from account.events.v1", ex);
        }
    }
}
