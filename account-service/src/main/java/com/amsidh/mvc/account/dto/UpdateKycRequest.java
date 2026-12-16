package com.amsidh.mvc.account.dto;

import com.amsidh.mvc.account.entity.KycStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload to update customer KYC contact details and verification status.
 */
public record UpdateKycRequest(
        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        String email,

        @NotBlank(message = "phone is required")
        @Pattern(regexp = "^(\\+\\d{1,3})?\\d{10}$", message = "phone must be 10 digits with optional country code")
        String phone,

        @NotBlank(message = "address is required")
        @Size(min = 5, max = 300, message = "address must be between 5 and 300 characters")
        String address,

        @NotNull(message = "kycStatus is required")
        KycStatus kycStatus
) {
}
