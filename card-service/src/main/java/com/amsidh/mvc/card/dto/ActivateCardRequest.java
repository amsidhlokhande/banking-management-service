package com.amsidh.mvc.card.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Request payload to activate an INACTIVE card and set its 4-digit PIN.
 */
public record ActivateCardRequest(
        @NotBlank(message = "pin is required")
        @Pattern(regexp = "^\\d{4}$", message = "pin must be exactly 4 digits")
        String pin
) {
}
