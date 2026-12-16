package com.amsidh.mvc.card.service.impl;

import com.amsidh.mvc.card.client.AccountServiceClient;
import com.amsidh.mvc.card.dto.AccountValidationDto;
import com.amsidh.mvc.card.dto.ActivateCardRequest;
import com.amsidh.mvc.card.dto.AuthorizeCardTxnRequest;
import com.amsidh.mvc.card.dto.CardDetailsResponse;
import com.amsidh.mvc.card.dto.CardResponse;
import com.amsidh.mvc.card.dto.CardTransactionResponse;
import com.amsidh.mvc.card.dto.IssueCardRequest;
import com.amsidh.mvc.card.dto.PageResponse;
import com.amsidh.mvc.card.dto.UpdateCardLimitsRequest;
import com.amsidh.mvc.card.dto.UpdateCardStatusRequest;
import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardNetwork;
import com.amsidh.mvc.card.entity.CardStatus;
import com.amsidh.mvc.card.entity.CardTransaction;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.entity.TxnStatus;
import com.amsidh.mvc.card.exception.BusinessValidationException;
import com.amsidh.mvc.card.exception.ResourceNotFoundException;
import com.amsidh.mvc.card.messaging.CardEventProducer;
import com.amsidh.mvc.card.repository.BankCardRepository;
import com.amsidh.mvc.card.repository.CardTransactionRepository;
import com.amsidh.mvc.card.util.PiiMaskingUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceImplTest {

    @Mock
    private BankCardRepository bankCardRepository;
    @Mock
    private CardTransactionRepository cardTransactionRepository;
    @Mock
    private AccountServiceClient accountServiceClient;
    @Mock
    private CardEventProducer cardEventProducer;

    private CardServiceImpl cardService;

    @BeforeEach
    void setUp() {
        Executor directExecutor = Runnable::run;
        cardService = new CardServiceImpl(
                bankCardRepository,
                cardTransactionRepository,
                accountServiceClient,
                cardEventProducer,
                directExecutor,
                List.of(new DebitCardSubService(), new CreditCardSubService())
        );
    }

    @Test
    void issueCard_createsInactiveMaskedCardAndPublishesEvent() {
        AccountValidationDto validation = new AccountValidationDto(
                "ACC100001", "CUST-101", "SAVINGS", "ACTIVE", "VERIFIED",
                new BigDecimal("75000.00"), BigDecimal.ZERO, true);
        when(accountServiceClient.validateAccount("ACC100001")).thenReturn(validation);
        when(bankCardRepository.existsByCardHash(anyString())).thenReturn(false);
        when(bankCardRepository.save(any(BankCard.class))).thenAnswer(inv -> {
            BankCard c = inv.getArgument(0);
            c.setId(10L);
            return c;
        });

        CardResponse response = cardService.issueCard(
                new IssueCardRequest("ACC100001", CardType.DEBIT, CardNetwork.VISA, null, null));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.status()).isEqualTo(CardStatus.INACTIVE);
        assertThat(response.cardNumberMasked()).startsWith("************");
        assertThat(response.cardLast4()).hasSize(4);
        assertThat(response.pinSet()).isFalse();
        assertThat(response.dailyLimit()).isEqualByComparingTo("50000.00");
        verify(cardEventProducer).publishCardEvent(eq("CARD_ISSUED"), any(BankCard.class), isNull(), isNull());
    }

    @Test
    void issueCard_throwsWhenAccountIneligible() {
        AccountValidationDto ineligible = new AccountValidationDto(
                "ACC100001", "CUST-101", "SAVINGS", "DORMANT", "PENDING",
                BigDecimal.ZERO, BigDecimal.ZERO, false);
        when(accountServiceClient.validateAccount("ACC100001")).thenReturn(ineligible);

        assertThatThrownBy(() -> cardService.issueCard(
                new IssueCardRequest("ACC100001", CardType.DEBIT, CardNetwork.VISA, null, null)))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("not eligible");
    }

    @Test
    void activateCard_setsPinHashAndActivatesCard() {
        BankCard inactive = BankCard.builder()
                .id(11L)
                .cardNumberMasked("************9999")
                .cardLast4("9999")
                .accountNumber("ACC100001")
                .customerId("CUST-101")
                .cardType(CardType.DEBIT)
                .cardNetwork(CardNetwork.VISA)
                .status(CardStatus.INACTIVE)
                .pinSet(false)
                .build();
        when(bankCardRepository.findById(11L)).thenReturn(Optional.of(inactive));
        when(bankCardRepository.save(any(BankCard.class))).thenAnswer(inv -> inv.getArgument(0));

        CardResponse response = cardService.activateCard(11L, new ActivateCardRequest("4321"));

        assertThat(response.status()).isEqualTo(CardStatus.ACTIVE);
        assertThat(response.pinSet()).isTrue();
        assertThat(inactive.getPinHash()).isEqualTo(PiiMaskingUtil.sha256Hex("4321"));
        verify(cardEventProducer).publishCardEvent(eq("CARD_STATUS_CHANGED"), eq(inactive), isNull(), isNull());
    }

    @Test
    void updateCardStatus_blocksUnblockingPermanentlyBlockedCard() {
        BankCard blocked = BankCard.builder()
                .id(12L)
                .status(CardStatus.BLOCKED)
                .pinSet(true)
                .build();
        when(bankCardRepository.findById(12L)).thenReturn(Optional.of(blocked));

        assertThatThrownBy(() -> cardService.updateCardStatus(12L, new UpdateCardStatusRequest(CardStatus.ACTIVE, "Unblock")))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("BLOCKED");
    }

    @Test
    void authorizeTransaction_savesTxnAndPublishesEventForActiveCreditCard() {
        BankCard activeCredit = BankCard.builder()
                .id(20L)
                .cardNumberMasked("************4567")
                .cardLast4("4567")
                .accountNumber("ACC200001")
                .customerId("CUST-202")
                .cardType(CardType.CREDIT)
                .cardNetwork(CardNetwork.MASTERCARD)
                .status(CardStatus.ACTIVE)
                .pinSet(true)
                .pinHash(PiiMaskingUtil.sha256Hex("1234"))
                .dailyLimit(new BigDecimal("100000.00"))
                .creditLimit(new BigDecimal("200000.00"))
                .availableCredit(new BigDecimal("200000.00"))
                .dailySpentAmount(BigDecimal.ZERO)
                .build();
        when(bankCardRepository.findById(20L)).thenReturn(Optional.of(activeCredit));
        when(bankCardRepository.save(any(BankCard.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cardTransactionRepository.save(any(CardTransaction.class))).thenAnswer(inv -> {
            CardTransaction txn = inv.getArgument(0);
            txn.setId(500L);
            return txn;
        });

        CardTransactionResponse response = cardService.authorizeTransaction(
                20L, new AuthorizeCardTxnRequest("Amazon India", new BigDecimal("15000.00"), "1234"));

        assertThat(response.id()).isEqualTo(500L);
        assertThat(response.status()).isEqualTo(TxnStatus.AUTHORIZED);
        assertThat(activeCredit.getAvailableCredit()).isEqualByComparingTo("185000.00");
        verify(cardEventProducer).publishCardEvent(
                eq("CARD_TXN_AUTHORIZED"), eq(activeCredit), eq(new BigDecimal("15000.00")), eq("Amazon India"));
    }

    @Test
    void getCardDetails_returnsCardAndRecentTransactionsConcurrently() {
        BankCard card = BankCard.builder()
                .id(30L)
                .cardNumberMasked("************1111")
                .cardLast4("1111")
                .accountNumber("ACC300001")
                .customerId("CUST-303")
                .cardType(CardType.DEBIT)
                .cardNetwork(CardNetwork.RUPAY)
                .status(CardStatus.ACTIVE)
                .pinSet(true)
                .dailyLimit(new BigDecimal("50000.00"))
                .creditLimit(BigDecimal.ZERO)
                .availableCredit(BigDecimal.ZERO)
                .dailySpentAmount(BigDecimal.ZERO)
                .build();
        CardTransaction txn = CardTransaction.builder()
                .id(1L)
                .txnRef("TXN-ABC")
                .cardId(30L)
                .accountNumber("ACC300001")
                .cardType(CardType.DEBIT)
                .merchantName("Flipkart")
                .amount(new BigDecimal("1200.00"))
                .status(TxnStatus.AUTHORIZED)
                .authorizedAt(Instant.now())
                .build();
        when(bankCardRepository.findById(30L)).thenReturn(Optional.of(card));
        when(cardTransactionRepository.findTop10ByCardIdOrderByAuthorizedAtDesc(30L)).thenReturn(List.of(txn));

        CardDetailsResponse details = cardService.getCardDetails(30L);

        assertThat(details.card().id()).isEqualTo(30L);
        assertThat(details.recentTransactions()).hasSize(1);
        assertThat(details.recentTransactions().getFirst().merchantName()).isEqualTo("Flipkart");
    }

    @Test
    void getCardDetails_unwrapsResourceNotFoundException() {
        when(bankCardRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.getCardDetails(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void updateLimitsAndGetCardsByAccount_workAsExpected() {
        BankCard card = BankCard.builder()
                .id(40L)
                .cardNumberMasked("************2222")
                .cardLast4("2222")
                .accountNumber("ACC400001")
                .customerId("CUST-404")
                .cardType(CardType.DEBIT)
                .cardNetwork(CardNetwork.VISA)
                .status(CardStatus.ACTIVE)
                .dailyLimit(new BigDecimal("50000.00"))
                .creditLimit(BigDecimal.ZERO)
                .availableCredit(BigDecimal.ZERO)
                .dailySpentAmount(BigDecimal.ZERO)
                .build();
        when(bankCardRepository.findById(40L)).thenReturn(Optional.of(card));
        when(bankCardRepository.save(any(BankCard.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bankCardRepository.findByAccountNumber(eq("ACC400001"), any()))
                .thenReturn(new PageImpl<>(List.of(card)));

        CardResponse updated = cardService.updateCardLimits(40L, new UpdateCardLimitsRequest(new BigDecimal("80000.00"), null));
        PageResponse<CardResponse> page = cardService.getCardsByAccount("ACC400001", PageRequest.of(0, 10));

        assertThat(updated.dailyLimit()).isEqualByComparingTo("80000.00");
        assertThat(page.totalElements()).isEqualTo(1);
    }
}
