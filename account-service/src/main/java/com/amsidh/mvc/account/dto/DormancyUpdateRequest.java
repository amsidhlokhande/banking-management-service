package com.amsidh.mvc.account.dto;

import com.amsidh.mvc.account.entity.AccountStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload to transition an account between ACTIVE, INACTIVE, DORMANT, FROZEN, or CLOSED.
 */
public record DormancyUpdateRequest(
        @NotNull(message = "targetStatus is required")
        AccountStatus targetStatus,

        @Size(max = 255, message = "reason must not exceed 255 characters")
        String reason
) {
}
