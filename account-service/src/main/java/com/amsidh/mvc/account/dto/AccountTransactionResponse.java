package com.amsidh.mvc.account.dto;

import com.amsidh.mvc.account.entity.TransactionChannel;
import com.amsidh.mvc.account.entity.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Ledger transaction view returned in transaction responses and account summaries.
 */
public record AccountTransactionResponse(
        String transactionRef,
        String accountNumber,
        TransactionType txnType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        TransactionChannel channel,
        String description,
        Instant txnTimestamp
) {
}
