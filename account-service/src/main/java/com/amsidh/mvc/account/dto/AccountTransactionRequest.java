package com.amsidh.mvc.account.dto;

import com.amsidh.mvc.account.entity.TransactionChannel;
import com.amsidh.mvc.account.entity.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Request payload to execute a CREDIT (deposit) or DEBIT (withdrawal) transaction.
 */
public record AccountTransactionRequest(
        @NotNull(message = "txnType is required (CREDIT or DEBIT)")
        TransactionType txnType,

        @NotNull(message = "amount is required")
        @DecimalMin(value = "0.01", message = "amount must be at least 0.01")
        BigDecimal amount,

        TransactionChannel channel,

        @NotBlank(message = "description is required")
        @Size(max = 255, message = "description must not exceed 255 characters")
        String description,

        @Size(max = 48, message = "transactionRef must not exceed 48 characters")
        String transactionRef
) {
}
