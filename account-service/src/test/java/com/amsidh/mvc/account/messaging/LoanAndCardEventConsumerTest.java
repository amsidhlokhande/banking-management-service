package com.amsidh.mvc.account.messaging;

import com.amsidh.mvc.account.dto.AccountTransactionRequest;
import com.amsidh.mvc.account.entity.TransactionChannel;
import com.amsidh.mvc.account.entity.TransactionType;
import com.amsidh.mvc.account.exception.ResourceNotFoundException;
import com.amsidh.mvc.account.service.AccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class LoanAndCardEventConsumerTest {

    @Mock
    private AccountService accountService;

    private LoanAndCardEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new LoanAndCardEventConsumer(accountService, new ObjectMapper().findAndRegisterModules());
    }

    @Test
    void onLoanDisbursedShouldCreditAccount() {
        String json = """
                {
                  "eventId": "evt-loan-1",
                  "eventType": "LOAN_DISBURSED",
                  "accountNumber": "ACC100000000001",
                  "loanNumber": "LN-9001",
                  "amount": 25000.00,
                  "correlationId": "corr-loan-1"
                }
                """;

        consumer.onLoanEvent(json, "corr-header-1");

        ArgumentCaptor<AccountTransactionRequest> captor = ArgumentCaptor.forClass(AccountTransactionRequest.class);
        verify(accountService).processTransaction(eq("ACC100000000001"), captor.capture());
        assertThat(captor.getValue().txnType()).isEqualTo(TransactionType.CREDIT);
        assertThat(captor.getValue().channel()).isEqualTo(TransactionChannel.LOAN_EVENT);
        assertThat(captor.getValue().amount()).isEqualByComparingTo("25000.00");
        assertThat(captor.getValue().transactionRef()).isEqualTo("evt-loan-1");
    }

    @Test
    void onEmiPaidShouldRefreshActivity() {
        String json = """
                {
                  "eventId": "evt-emi-1",
                  "eventType": "EMI_PAID",
                  "accountNumber": "ACC100000000001",
                  "loanNumber": "LN-9001",
                  "amount": 2500.00
                }
                """;

        consumer.onLoanEvent(json, null);
        verify(accountService).recordActivity("ACC100000000001");
    }

    @Test
    void onCardDebitAuthorizedShouldDebitAccount() {
        String json = """
                {
                  "eventId": "evt-card-1",
                  "eventType": "CARD_TXN_AUTHORIZED",
                  "accountNumber": "ACC100000000001",
                  "cardType": "DEBIT",
                  "amount": 1200.50,
                  "merchantName": "Metro Mart"
                }
                """;

        consumer.onCardEvent(json, "corr-card-1");

        ArgumentCaptor<AccountTransactionRequest> captor = ArgumentCaptor.forClass(AccountTransactionRequest.class);
        verify(accountService).processTransaction(eq("ACC100000000001"), captor.capture());
        assertThat(captor.getValue().txnType()).isEqualTo(TransactionType.DEBIT);
        assertThat(captor.getValue().channel()).isEqualTo(TransactionChannel.CARD_EVENT);
        assertThat(captor.getValue().amount()).isEqualByComparingTo(new BigDecimal("1200.50"));
    }

    @Test
    void shouldHandleInvalidJsonAndBusinessExceptionsSafely() {
        assertThatThrownBy(() -> consumer.onLoanEvent("{not-json", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> consumer.onCardEvent("{not-json", null))
                .isInstanceOf(IllegalArgumentException.class);

        doThrow(new ResourceNotFoundException("ERR_ACCOUNT_NOT_FOUND", "missing", "check"))
                .when(accountService).recordActivity("MISSING");
        String json = """
                {
                  "eventId": "evt-card-2",
                  "eventType": "CARD_TXN_AUTHORIZED",
                  "accountNumber": "MISSING",
                  "cardType": "CREDIT",
                  "amount": 100.00
                }
                """;
        assertThatCode(() -> consumer.onCardEvent(json, null)).doesNotThrowAnyException();
    }
}
