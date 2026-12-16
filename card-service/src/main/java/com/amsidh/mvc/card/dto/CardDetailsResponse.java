package com.amsidh.mvc.card.dto;

import java.util.List;

/**
 * Combined card summary and recent authorization transactions.
 */
public record CardDetailsResponse(
        CardResponse card,
        List<CardTransactionResponse> recentTransactions
) {
}
