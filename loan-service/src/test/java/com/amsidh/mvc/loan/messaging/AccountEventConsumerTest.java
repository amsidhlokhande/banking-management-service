package com.amsidh.mvc.loan.messaging;

import com.amsidh.mvc.loan.entity.AccountWatchStatus;
import com.amsidh.mvc.loan.entity.LoanApplication;
import com.amsidh.mvc.loan.entity.LoanStatus;
import com.amsidh.mvc.loan.entity.LoanType;
import com.amsidh.mvc.loan.repository.LoanApplicationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountEventConsumerTest {

    @Mock
    private LoanApplicationRepository loanRepository;

    private AccountEventConsumer consumer;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        consumer = new AccountEventConsumer(objectMapper, loanRepository);
    }

    @Test
    void shouldFlagActiveLoansWhenAccountBecomesDormant() {
        LoanApplication loan = LoanApplication.builder()
                .loanNumber("LN-9001")
                .accountNumber("ACC-8888")
                .customerId("CUST-1")
                .loanType(LoanType.PERSONAL)
                .status(LoanStatus.DISBURSED)
                .principalAmount(new BigDecimal("100000.00"))
                .accountWatchStatus(AccountWatchStatus.NORMAL)
                .build();

        when(loanRepository.findByAccountNumberAndStatusIn(eq("ACC-8888"), anyCollection()))
                .thenReturn(List.of(loan));

        String payload = """
                {
                  "eventId": "evt-1",
                  "eventType": "ACCOUNT_STATUS_CHANGED",
                  "accountNumber": "ACC-8888",
                  "accountStatus": "DORMANT",
                  "correlationId": "corr-999"
                }
                """;

        consumer.onAccountEvent(payload);

        assertThat(loan.getAccountWatchStatus()).isEqualTo(AccountWatchStatus.ACCOUNT_DORMANT_ALERT);
        verify(loanRepository).saveAll(List.of(loan));
    }

    @Test
    void shouldIgnoreNonDormantOrMalformedPayloadsGracefully() {
        String activePayload = """
                {
                  "eventId": "evt-2",
                  "eventType": "ACCOUNT_STATUS_CHANGED",
                  "accountNumber": "ACC-8888",
                  "accountStatus": "ACTIVE"
                }
                """;

        consumer.onAccountEvent(activePayload);
        assertThatThrownBy(() -> consumer.onAccountEvent("{not-valid-json"))
                .isInstanceOf(IllegalArgumentException.class);

        verify(loanRepository, never()).saveAll(anyCollection());
    }
}
