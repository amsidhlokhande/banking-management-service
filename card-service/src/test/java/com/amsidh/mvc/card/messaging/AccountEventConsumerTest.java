package com.amsidh.mvc.card.messaging;

import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardStatus;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.repository.BankCardRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountEventConsumerTest {

    @Mock
    private BankCardRepository bankCardRepository;
    @Mock
    private CardEventProducer cardEventProducer;

    private AccountEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new AccountEventConsumer(new ObjectMapper().findAndRegisterModules(), bankCardRepository, cardEventProducer);
    }

    @Test
    void handleAccountEvent_freezesActiveDebitCardsOnDormantOrFrozenOrClosed() {
        BankCard debit1 = BankCard.builder()
                .id(1L).accountNumber("ACC100001").cardType(CardType.DEBIT).status(CardStatus.ACTIVE).build();
        when(bankCardRepository.findByAccountNumberAndCardTypeAndStatus("ACC100001", CardType.DEBIT, CardStatus.ACTIVE))
                .thenReturn(List.of(debit1));
        when(bankCardRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        String json = """
                {
                  "eventId": "evt-1",
                  "eventType": "ACCOUNT_STATUS_CHANGED",
                  "accountNumber": "ACC100001",
                  "accountType": "SAVINGS",
                  "accountStatus": "DORMANT",
                  "correlationId": "corr-kafka-1"
                }
                """;

        consumer.handleAccountEvent(json);

        assertThat(debit1.getStatus()).isEqualTo(CardStatus.FROZEN);
        verify(bankCardRepository).saveAll(List.of(debit1));
        verify(cardEventProducer).publishCardEvent(eq("CARD_STATUS_CHANGED"), eq(debit1), isNull(), isNull());
    }

    @Test
    void handleAccountEvent_ignoresActiveAccountStatus() {
        String json = """
                {
                  "eventId": "evt-2",
                  "eventType": "ACCOUNT_STATUS_CHANGED",
                  "accountNumber": "ACC100001",
                  "accountStatus": "ACTIVE"
                }
                """;

        consumer.handleAccountEvent(json);

        verify(bankCardRepository, never()).saveAll(anyList());
    }

    @Test
    void handleAccountEvent_throwsOnMalformedJson() {
        assertThatThrownBy(() -> consumer.handleAccountEvent("{invalid-json"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
