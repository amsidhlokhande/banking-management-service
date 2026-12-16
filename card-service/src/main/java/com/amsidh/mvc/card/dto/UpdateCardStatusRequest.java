package com.amsidh.mvc.card.dto;

import com.amsidh.mvc.card.entity.CardStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload to transition a card between ACTIVE, FROZEN, and BLOCKED states.
 */
public record UpdateCardStatusRequest(
        @NotNull(message = "status is required")
        CardStatus status,

        @Size(max = 200, message = "reason must not exceed 200 characters")
        String reason
) {
}
