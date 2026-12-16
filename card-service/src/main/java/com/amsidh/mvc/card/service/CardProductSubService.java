package com.amsidh.mvc.card.service;

import com.amsidh.mvc.card.dto.AccountValidationDto;
import com.amsidh.mvc.card.dto.IssueCardRequest;
import com.amsidh.mvc.card.dto.UpdateCardLimitsRequest;
import com.amsidh.mvc.card.entity.BankCard;
import com.amsidh.mvc.card.entity.CardType;

import java.math.BigDecimal;

/**
 * Strategy contract for card-type-specific limits, initialization, and authorization rules.
 */
public interface CardProductSubService {

    CardType supportedType();

    void initializeCardLimits(BankCard card, IssueCardRequest request);

    void validateAndApplyAuthorization(BankCard card, BigDecimal amount, AccountValidationDto accountValidation);

    void updateLimits(BankCard card, UpdateCardLimitsRequest request);
}
