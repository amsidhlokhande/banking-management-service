package com.amsidh.mvc.loan.client;

import com.amsidh.mvc.loan.dto.AccountValidationDto;
import com.amsidh.mvc.loan.dto.ApiResponse;
import com.amsidh.mvc.loan.exception.BaseBusinessException;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import com.amsidh.mvc.loan.exception.ExternalServiceException;
import com.amsidh.mvc.loan.util.PiiMaskingUtil;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * HTTP client communicating with account-service using an OTel-observed RestClient.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AccountServiceClient {

    private static final ParameterizedTypeReference<ApiResponse<AccountValidationDto>> VALIDATION_RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient accountServiceRestClient;

    /**
     * Validates that the customer account exists, is ACTIVE, KYC-verified, and eligible for a loan.
     */
    @CircuitBreaker(name = "accountService", fallbackMethod = "validateAccountFallback")
    public AccountValidationDto validateAccount(String accountNumber) {
        String maskedAccount = PiiMaskingUtil.maskAccountOrCard(accountNumber);
        log.debug("Calling account-service validation for account={}", maskedAccount);

        try {
            ApiResponse<AccountValidationDto> response = accountServiceRestClient.get()
                    .uri("/api/v1/accounts/{accountNumber}/validation", accountNumber)
                    .retrieve()
                    .body(VALIDATION_RESPONSE_TYPE);

            if (response == null || response.getData() == null) {
                throw new ExternalServiceException(
                        "ERR_ACCOUNT_SERVICE_UNAVAILABLE",
                        "Empty validation response received from account-service",
                        "Retry once account-service responds with a valid payload."
                );
            }
            return response.getData();
        } catch (HttpClientErrorException ex) {
            log.warn("Account validation rejected by account-service account={} status={}",
                    maskedAccount, ex.getStatusCode().value());
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_ACCOUNT_INELIGIBLE",
                    "Account is missing or ineligible for loan processing: " + maskedAccount,
                    "Ensure the bank account exists, is ACTIVE, and has VERIFIED KYC."
            );
        } catch (HttpServerErrorException | ResourceAccessException ex) {
            log.error("Account-service failure during validation account={}: {}", maskedAccount, ex.getMessage());
            throw new ExternalServiceException(
                    "ERR_ACCOUNT_SERVICE_UNAVAILABLE",
                    "Account-service is currently unavailable for account validation",
                    "Retry after verifying account-service health."
            );
        } catch (RestClientException ex) {
            log.error("Unexpected RestClient error calling account-service account={}: {}",
                    maskedAccount, ex.getMessage());
            throw new ExternalServiceException(
                    "ERR_ACCOUNT_SERVICE_UNAVAILABLE",
                    "Failed to communicate with account-service",
                    "Retry after checking network connectivity to account-service."
            );
        }
    }

    @SuppressWarnings("unused")
    private AccountValidationDto validateAccountFallback(String accountNumber, Throwable ex) {
        if (ex instanceof BaseBusinessException businessEx && !(ex instanceof ExternalServiceException)) {
            throw businessEx;
        }
        String maskedAccount = PiiMaskingUtil.maskAccountOrCard(accountNumber);
        if (ex instanceof CallNotPermittedException) {
            log.warn("Circuit breaker OPEN for account-service validation account={}", maskedAccount);
        } else {
            log.warn("Circuit breaker fallback triggered for account={} cause={}", maskedAccount, ex.getMessage());
        }
        throw new ExternalServiceException(
                "ERR_ACCOUNT_SERVICE_UNAVAILABLE",
                "Account-service circuit breaker active or service temporarily unavailable",
                "Retry after verifying account-service health."
        );
    }
}
