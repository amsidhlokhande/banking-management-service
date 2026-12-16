package com.amsidh.mvc.card.client;

import com.amsidh.mvc.card.dto.AccountValidationDto;
import com.amsidh.mvc.card.dto.ApiResponse;
import com.amsidh.mvc.card.exception.BaseBusinessException;
import com.amsidh.mvc.card.exception.BusinessValidationException;
import com.amsidh.mvc.card.exception.ExternalServiceException;
import com.amsidh.mvc.card.exception.ResourceNotFoundException;
import com.amsidh.mvc.card.util.PiiMaskingUtil;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Observed HTTP client communicating with account-service for account, KYC, and balance validation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AccountServiceClient {

    private static final String CORRELATION_HEADER = "X-Correlation-Id";
    private static final ParameterizedTypeReference<ApiResponse<AccountValidationDto>> VALIDATION_RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient observedRestClient;

    @Value("${clients.account-service.base-url:http://localhost:8081}")
    private String accountServiceBaseUrl;

    @CircuitBreaker(name = "accountService", fallbackMethod = "validateAccountFallback")
    public AccountValidationDto validateAccount(String accountNumber) {
        String maskedAccount = PiiMaskingUtil.maskAccountOrCard(accountNumber);
        String url = accountServiceBaseUrl + "/api/v1/accounts/{accountNumber}/validation";
        String correlationId = MDC.get("correlationId");

        log.info("Calling account-service validation for account={}", maskedAccount);
        try {
            RestClient.RequestHeadersSpec<?> spec = observedRestClient.get()
                    .uri(url, accountNumber);
            if (StringUtils.hasText(correlationId)) {
                spec = spec.header(CORRELATION_HEADER, correlationId);
            }

            ApiResponse<AccountValidationDto> response = spec.retrieve().body(VALIDATION_RESPONSE_TYPE);
            if (response == null || response.data() == null) {
                throw new ExternalServiceException(
                        "ERR_ACCOUNT_SERVICE_UNAVAILABLE",
                        "Empty validation payload returned from account-service for account " + maskedAccount,
                        "Verify account-service API response contract and retry.");
            }
            return response.data();
        } catch (HttpClientErrorException.NotFound ex) {
            log.warn("Account not found in account-service for account={}", maskedAccount);
            throw new ResourceNotFoundException(
                    "ERR_CARD_NOT_FOUND",
                    "Linked account not found: " + maskedAccount,
                    "Verify the accountNumber exists in account-service.");
        } catch (HttpClientErrorException ex) {
            log.warn("Account validation rejected by account-service status={} account={}",
                    ex.getStatusCode().value(), maskedAccount);
            throw new BusinessValidationException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "ERR_ACCOUNT_INELIGIBLE",
                    "Account validation failed for account " + maskedAccount,
                    "Ensure the account is ACTIVE and KYC is VERIFIED.");
        } catch (HttpServerErrorException | ResourceAccessException ex) {
            log.error("account-service unavailable for account={}: {}", maskedAccount, ex.getMessage());
            throw new ExternalServiceException(
                    "ERR_ACCOUNT_SERVICE_UNAVAILABLE",
                    "account-service is currently unavailable or timed out",
                    "Retry after verifying account-service availability.");
        } catch (RestClientException ex) {
            log.error("Unexpected RestClient error calling account-service for account={}: {}",
                    maskedAccount, ex.getMessage());
            throw new ExternalServiceException(
                    "ERR_ACCOUNT_SERVICE_UNAVAILABLE",
                    "Failed to communicate with account-service",
                    "Retry after verifying account-service connectivity.");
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
                "account-service circuit breaker active or service temporarily unavailable",
                "Retry after verifying account-service availability.");
    }
}
