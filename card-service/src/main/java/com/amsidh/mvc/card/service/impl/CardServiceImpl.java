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
import com.amsidh.mvc.card.security.SecurityContextHelper;
import com.amsidh.mvc.card.service.CardProductSubService;
import com.amsidh.mvc.card.service.CardService;
import com.amsidh.mvc.card.util.PiiMaskingUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

/**
 * Orchestrates Debit and Credit card lifecycle workflows across product sub-services,
 * account-service validation, JPA persistence, and Kafka domain events.
 */
@Service
@Slf4j
public class CardServiceImpl implements CardService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Map<CardNetwork, String> NETWORK_BIN_PREFIX = Map.of(
            CardNetwork.VISA, "4532",
            CardNetwork.MASTERCARD, "5412",
            CardNetwork.RUPAY, "6074"
    );

    private final BankCardRepository bankCardRepository;
    private final CardTransactionRepository cardTransactionRepository;
    private final AccountServiceClient accountServiceClient;
    private final CardEventProducer cardEventProducer;
    private final Executor tracedAsyncExecutor;
    private final Map<CardType, CardProductSubService> subServices;

    public CardServiceImpl(
            BankCardRepository bankCardRepository,
            CardTransactionRepository cardTransactionRepository,
            AccountServiceClient accountServiceClient,
            CardEventProducer cardEventProducer,
            @Qualifier("tracedAsyncExecutor") Executor tracedAsyncExecutor,
            List<CardProductSubService> productSubServices) {
        this.bankCardRepository = bankCardRepository;
        this.cardTransactionRepository = cardTransactionRepository;
        this.accountServiceClient = accountServiceClient;
        this.cardEventProducer = cardEventProducer;
        this.tracedAsyncExecutor = tracedAsyncExecutor;
        this.subServices = new EnumMap<>(CardType.class);
        productSubServices.forEach(svc -> this.subServices.put(svc.supportedType(), svc));
    }

    @Override
    @Transactional
    public CardResponse issueCard(IssueCardRequest request) {
        AccountValidationDto validation = accountServiceClient.validateAccount(request.accountNumber());
        if (!validation.eligibleForCard()) {
            throw new BusinessValidationException(
                    "ERR_ACCOUNT_INELIGIBLE",
                    "Account is not eligible for card issuance",
                    "Ensure account status is ACTIVE and KYC status is VERIFIED.");
        }

        String rawCardNumber = generateUniqueCardNumber(request.cardNetwork());
        String cardLast4 = rawCardNumber.substring(rawCardNumber.length() - 4);
        LocalDate expiry = LocalDate.now().plusYears(5);

        BankCard card = BankCard.builder()
                .cardNumberMasked(PiiMaskingUtil.maskAccountOrCard(rawCardNumber))
                .cardLast4(cardLast4)
                .cardHash(PiiMaskingUtil.sha256Hex(rawCardNumber))
                .accountNumber(request.accountNumber())
                .customerId(validation.customerId())
                .cardType(request.cardType())
                .cardNetwork(request.cardNetwork())
                .status(CardStatus.INACTIVE)
                .expiryMonth(expiry.getMonthValue())
                .expiryYear(expiry.getYear())
                .pinSet(false)
                .build();

        resolveSubService(request.cardType()).initializeCardLimits(card, request);
        BankCard savedCard = bankCardRepository.save(card);

        log.info("Issued cardId={} cardType={} network={} maskedCard={} account={}",
                savedCard.getId(), savedCard.getCardType(), savedCard.getCardNetwork(),
                savedCard.getCardNumberMasked(), PiiMaskingUtil.maskAccountOrCard(savedCard.getAccountNumber()));

        cardEventProducer.publishCardEvent("CARD_ISSUED", savedCard, null, null);
        return CardResponse.from(savedCard);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "cardDetails", key = "#cardId")
    public CardResponse activateCard(Long cardId, ActivateCardRequest request) {
        BankCard card = findCardOrThrow(cardId);
        SecurityContextHelper.assertOwnerOrStaff(card.getCustomerId());
        if (card.getStatus() != CardStatus.INACTIVE) {
            throw new BusinessValidationException(
                    "ERR_CARD_INVALID_STATE",
                    "Only INACTIVE cards can be activated; current status=" + card.getStatus(),
                    "Use PATCH /status to unfreeze a FROZEN card.");
        }

        card.setPinHash(PiiMaskingUtil.sha256Hex(request.pin()));
        card.setPinSet(true);
        card.setStatus(CardStatus.ACTIVE);

        BankCard savedCard = bankCardRepository.save(card);
        log.info("Activated cardId={} maskedCard={} pin={}",
                savedCard.getId(), savedCard.getCardNumberMasked(), PiiMaskingUtil.fullMask(request.pin()));

        cardEventProducer.publishCardEvent("CARD_STATUS_CHANGED", savedCard, null, null);
        return CardResponse.from(savedCard);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "cardDetails", key = "#cardId")
    public CardResponse updateCardStatus(Long cardId, UpdateCardStatusRequest request) {
        BankCard card = findCardOrThrow(cardId);
        SecurityContextHelper.assertOwnerOrStaff(card.getCustomerId());
        CardStatus target = request.status();
        validateStatusTransition(card, target);

        card.setStatus(target);
        BankCard savedCard = bankCardRepository.save(card);
        log.info("Updated status cardId={} newStatus={} reason={}",
                savedCard.getId(), target, request.reason());

        cardEventProducer.publishCardEvent("CARD_STATUS_CHANGED", savedCard, null, null);
        return CardResponse.from(savedCard);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "cardDetails", key = "#cardId")
    public CardTransactionResponse authorizeTransaction(Long cardId, AuthorizeCardTxnRequest request) {
        BankCard card = findCardOrThrow(cardId);
        SecurityContextHelper.assertOwnerOrStaff(card.getCustomerId());
        if (card.getStatus() != CardStatus.ACTIVE || !card.isPinSet()) {
            throw new BusinessValidationException(
                    "ERR_CARD_INVALID_STATE",
                    "Card must be ACTIVE with PIN configured to authorize transactions",
                    "Activate the card and set a 4-digit PIN before transacting.");
        }

        if (StringUtils.hasText(request.pin())
                && !PiiMaskingUtil.sha256Hex(request.pin()).equals(card.getPinHash())) {
            throw new BusinessValidationException(
                    HttpStatus.UNAUTHORIZED,
                    "ERR_CARD_VALIDATION_FAILED",
                    "Invalid card PIN supplied",
                    "Verify the 4-digit PIN and retry.");
        }

        AccountValidationDto accountValidation = card.getCardType() == CardType.DEBIT
                ? accountServiceClient.validateAccount(card.getAccountNumber())
                : null;

        resolveSubService(card.getCardType())
                .validateAndApplyAuthorization(card, request.amount(), accountValidation);
        bankCardRepository.save(card);

        CardTransaction txn = CardTransaction.builder()
                .txnRef("TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase())
                .cardId(card.getId())
                .accountNumber(card.getAccountNumber())
                .cardType(card.getCardType())
                .merchantName(request.merchantName())
                .amount(request.amount().setScale(2, RoundingMode.HALF_UP))
                .status(TxnStatus.AUTHORIZED)
                .authorizedAt(Instant.now())
                .build();

        CardTransaction savedTxn = cardTransactionRepository.save(txn);
        log.info("Authorized txnRef={} cardId={} cardType={} amount={} merchant={}",
                savedTxn.getTxnRef(), card.getId(), card.getCardType(), savedTxn.getAmount(), savedTxn.getMerchantName());

        cardEventProducer.publishCardEvent(
                "CARD_TXN_AUTHORIZED", card, savedTxn.getAmount(), savedTxn.getMerchantName());
        return CardTransactionResponse.from(savedTxn);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "cardDetails", key = "#cardId")
    public CardResponse updateCardLimits(Long cardId, UpdateCardLimitsRequest request) {
        BankCard card = findCardOrThrow(cardId);
        if (card.getStatus() == CardStatus.BLOCKED || card.getStatus() == CardStatus.EXPIRED) {
            throw new BusinessValidationException(
                    "ERR_CARD_INVALID_STATE",
                    "Cannot update limits on a " + card.getStatus() + " card",
                    "Issue a new card instead.");
        }

        resolveSubService(card.getCardType()).updateLimits(card, request);
        BankCard savedCard = bankCardRepository.save(card);
        log.info("Updated limits cardId={} dailyLimit={} creditLimit={}",
                savedCard.getId(), savedCard.getDailyLimit(), savedCard.getCreditLimit());
        return CardResponse.from(savedCard);
    }

    @Override
    @Cacheable(cacheNames = "cardDetails", key = "#cardId")
    public CardDetailsResponse getCardDetails(Long cardId) {
        CompletableFuture<CardResponse> cardFuture = CompletableFuture.supplyAsync(
                () -> CardResponse.from(findCardOrThrow(cardId)), tracedAsyncExecutor);
        CompletableFuture<List<CardTransactionResponse>> txnsFuture = CompletableFuture.supplyAsync(
                () -> cardTransactionRepository.findTop10ByCardIdOrderByAuthorizedAtDesc(cardId)
                        .stream()
                        .map(CardTransactionResponse::from)
                        .toList(),
                tracedAsyncExecutor);

        try {
            return cardFuture.thenCombine(txnsFuture, CardDetailsResponse::new).join();
        } catch (CompletionException ex) {
            if (ex.getCause() instanceof RuntimeException runtimeEx) {
                throw runtimeEx;
            }
            throw ex;
        }
    }

    @Override
    public PageResponse<CardResponse> getCardsByAccount(String accountNumber, Pageable pageable) {
        if (!SecurityContextHelper.isPrivilegedStaffOrService()) {
            AccountValidationDto validation = accountServiceClient.validateAccount(accountNumber);
            SecurityContextHelper.assertOwnerOrStaff(validation.customerId());
        }
        Page<CardResponse> page = bankCardRepository.findByAccountNumber(accountNumber, pageable)
                .map(CardResponse::from);
        return PageResponse.from(page);
    }

    private BankCard findCardOrThrow(Long cardId) {
        return bankCardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "ERR_CARD_NOT_FOUND",
                        "Card not found for cardId=" + cardId,
                        "Verify the cardId and retry."));
    }

    private CardProductSubService resolveSubService(CardType cardType) {
        CardProductSubService subService = subServices.get(cardType);
        if (subService == null) {
            throw new BusinessValidationException(
                    HttpStatus.BAD_REQUEST,
                    "ERR_CARD_VALIDATION_FAILED",
                    "Unsupported card type: " + cardType,
                    "Use DEBIT or CREDIT.");
        }
        return subService;
    }

    private void validateStatusTransition(BankCard card, CardStatus target) {
        CardStatus current = card.getStatus();
        if (current == CardStatus.BLOCKED || current == CardStatus.EXPIRED) {
            throw new BusinessValidationException(
                    "ERR_CARD_INVALID_STATE",
                    "Card in " + current + " state cannot be transitioned to " + target,
                    "BLOCKED and EXPIRED cards are permanent; issue a replacement card.");
        }
        if (target != CardStatus.ACTIVE && target != CardStatus.FROZEN && target != CardStatus.BLOCKED) {
            throw new BusinessValidationException(
                    "ERR_CARD_INVALID_STATE",
                    "Unsupported target status transition: " + target,
                    "Allowed status targets are ACTIVE, FROZEN, or BLOCKED.");
        }
        if (target == CardStatus.ACTIVE && !card.isPinSet()) {
            throw new BusinessValidationException(
                    "ERR_CARD_INVALID_STATE",
                    "Card cannot be set to ACTIVE before PIN activation",
                    "Call POST /api/v1/cards/{cardId}/activate with a 4-digit PIN first.");
        }
    }

    private String generateUniqueCardNumber(CardNetwork network) {
        String prefix = NETWORK_BIN_PREFIX.getOrDefault(network, "4532");
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(prefix);
            while (sb.length() < 16) {
                sb.append(SECURE_RANDOM.nextInt(10));
            }
            String candidate = sb.toString();
            if (!bankCardRepository.existsByCardHash(PiiMaskingUtil.sha256Hex(candidate))) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique card number after 10 attempts");
    }
}
