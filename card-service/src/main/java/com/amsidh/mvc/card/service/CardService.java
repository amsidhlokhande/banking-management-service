package com.amsidh.mvc.card.service;

import com.amsidh.mvc.card.dto.ActivateCardRequest;
import com.amsidh.mvc.card.dto.AuthorizeCardTxnRequest;
import com.amsidh.mvc.card.dto.CardDetailsResponse;
import com.amsidh.mvc.card.dto.CardResponse;
import com.amsidh.mvc.card.dto.CardTransactionResponse;
import com.amsidh.mvc.card.dto.IssueCardRequest;
import com.amsidh.mvc.card.dto.PageResponse;
import com.amsidh.mvc.card.dto.UpdateCardLimitsRequest;
import com.amsidh.mvc.card.dto.UpdateCardStatusRequest;
import org.springframework.data.domain.Pageable;

/**
 * Primary service contract for card issuance, activation, status governance, limits, and spend authorization.
 */
public interface CardService {

    CardResponse issueCard(IssueCardRequest request);

    CardResponse activateCard(Long cardId, ActivateCardRequest request);

    CardResponse updateCardStatus(Long cardId, UpdateCardStatusRequest request);

    CardTransactionResponse authorizeTransaction(Long cardId, AuthorizeCardTxnRequest request);

    CardResponse updateCardLimits(Long cardId, UpdateCardLimitsRequest request);

    CardDetailsResponse getCardDetails(Long cardId);

    PageResponse<CardResponse> getCardsByAccount(String accountNumber, Pageable pageable);
}
