package com.amsidh.mvc.account.dto;

import com.amsidh.mvc.account.entity.AccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload to open a SAVINGS or CURRENT bank account with customer KYC details.
 */
public record CreateAccountRequest(
        @NotNull(message = "accountType is required (SAVINGS or CURRENT)")
        AccountType accountType,

        @NotBlank(message = "fullName is required")
        @Size(min = 2, max = 120, message = "fullName must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        String email,

        @NotBlank(message = "phone is required")
        @Pattern(regexp = "^(\\+\\d{1,3})?\\d{10}$", message = "phone must be 10 digits with optional country code")
        String phone,

        @NotNull(message = "dateOfBirth is required")
        @Past(message = "dateOfBirth must be in the past")
        LocalDate dateOfBirth,

        @NotBlank(message = "panNumber is required")
        @Pattern(regexp = "^[A-Za-z]{5}[0-9]{4}[A-Za-z]$", message = "panNumber must match format ABCDE1234F")
        String panNumber,

        @NotBlank(message = "aadhaarNumber is required")
        @Pattern(regexp = "^[0-9]{12}$", message = "aadhaarNumber must be a 12-digit number")
        String aadhaarNumber,

        @NotBlank(message = "address is required")
        @Size(min = 5, max = 300, message = "address must be between 5 and 300 characters")
        String address,

        @NotNull(message = "initialDeposit is required")
        @DecimalMin(value = "0.00", message = "initialDeposit cannot be negative")
        BigDecimal initialDeposit
) {
}
