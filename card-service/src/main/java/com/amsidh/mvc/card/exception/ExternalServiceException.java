package com.amsidh.mvc.card.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an upstream service call (such as account-service) fails or times out (HTTP 503).
 */
public class ExternalServiceException extends BaseBusinessException {

    public ExternalServiceException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.SERVICE_UNAVAILABLE, errorCode, message, remediationHint);
    }
}
