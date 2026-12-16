package com.amsidh.mvc.card.dto;

import com.amsidh.mvc.card.entity.CardTransaction;
import com.amsidh.mvc.card.entity.CardType;
import com.amsidh.mvc.card.entity.TxnStatus;
import com.amsidh.mvc.card.util.PiiMaskingUtil;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Immutable response representation of a card authorization transaction.
 */
public record CardTransactionResponse(
        Long id,
        String txnRef,
        Long cardId,
        String accountNumberMasked,
        CardType cardType,
        String merchantName,
        BigDecimal amount,
        TxnStatus status,
        String declineReason,
        Instant authorizedAt
) {
    public static CardTransactionResponse from(CardTransaction txn) {
        return new CardTransactionResponse(
                txn.getId(),
                txn.getTxnRef(),
                txn.getCardId(),
                PiiMaskingUtil.maskAccountOrCard(txn.getAccountNumber()),
                txn.getCardType(),
                txn.getMerchantName(),
                txn.getAmount(),
                txn.getStatus(),
                txn.getDeclineReason(),
                txn.getAuthorizedAt()
        );
    }
}
