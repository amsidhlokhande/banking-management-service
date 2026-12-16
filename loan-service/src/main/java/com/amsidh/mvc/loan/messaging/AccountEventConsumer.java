package com.amsidh.mvc.loan.messaging;

import com.amsidh.mvc.loan.entity.AccountWatchStatus;
import com.amsidh.mvc.loan.entity.LoanApplication;
import com.amsidh.mvc.loan.entity.LoanStatus;
import com.amsidh.mvc.loan.repository.LoanApplicationRepository;
import com.amsidh.mvc.loan.util.PiiMaskingUtil;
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
 * Listens to account.events.v1 and flags active/applied loans when linked accounts turn dormant, frozen, or closed.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AccountEventConsumer {

    private static final String ACCOUNT_STATUS_CHANGED = "ACCOUNT_STATUS_CHANGED";
    private static final Set<String> WATCH_ALERT_STATUSES = Set.of("DORMANT", "FROZEN", "CLOSED");
    private static final List<LoanStatus> ACTIVE_OR_APPLIED_STATUSES =
            List.of(LoanStatus.APPLIED, LoanStatus.APPROVED, LoanStatus.DISBURSED);

    private final ObjectMapper objectMapper;
    private final LoanApplicationRepository loanApplicationRepository;

    @KafkaListener(
            topics = "${app.kafka.topics.account-events:account.events.v1}",
            groupId = "${spring.kafka.consumer.group-id:loan-service-group}"
    )
    @Transactional
    @CacheEvict(cacheNames = "loanDetails", allEntries = true)
    public void onAccountEvent(String payload) {
        if (!StringUtils.hasText(payload)) {
            log.warn("Ignoring empty payload from account.events.v1");
            return;
        }

        AccountDomainEvent event;
        try {
            event = objectMapper.readValue(payload, AccountDomainEvent.class);
        } catch (JsonProcessingException ex) {
            log.error("Failed to deserialize AccountDomainEvent payload: {}", ex.getMessage());
            throw new IllegalArgumentException("Malformed AccountDomainEvent payload", ex);
        }

        boolean injectedCorrelation = false;
        if (StringUtils.hasText(event.correlationId()) && !StringUtils.hasText(MDC.get("correlationId"))) {
            MDC.put("correlationId", event.correlationId());
            injectedCorrelation = true;
        }

        try {
            handleEvent(event);
        } finally {
            if (injectedCorrelation) {
                MDC.remove("correlationId");
            }
        }
    }

    private void handleEvent(AccountDomainEvent event) {
        if (!ACCOUNT_STATUS_CHANGED.equalsIgnoreCase(event.eventType())) {
            log.debug("Ignoring non-status-change eventType={}", event.eventType());
            return;
        }

        String status = event.accountStatus() != null ? event.accountStatus().trim().toUpperCase() : "";
        if (!WATCH_ALERT_STATUSES.contains(status) || !StringUtils.hasText(event.accountNumber())) {
            log.debug("Account status={} does not trigger loan watch alert for account={}",
                    status, PiiMaskingUtil.maskAccountOrCard(event.accountNumber()));
            return;
        }

        List<LoanApplication> impactedLoans = loanApplicationRepository
                .findByAccountNumberAndStatusIn(event.accountNumber(), ACTIVE_OR_APPLIED_STATUSES);

        if (impactedLoans.isEmpty()) {
            log.info("No active/applied loans found for account={} after status={}",
                    PiiMaskingUtil.maskAccountOrCard(event.accountNumber()), status);
            return;
        }

        impactedLoans.forEach(loan -> loan.setAccountWatchStatus(AccountWatchStatus.ACCOUNT_DORMANT_ALERT));
        loanApplicationRepository.saveAll(impactedLoans);
        log.warn("Flagged {} loan(s) with ACCOUNT_DORMANT_ALERT for account={} due to status={}",
                impactedLoans.size(), PiiMaskingUtil.maskAccountOrCard(event.accountNumber()), status);
    }
}
