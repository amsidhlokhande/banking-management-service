package com.amsidh.mvc.loan.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an upstream/downstream dependency (such as account-service) fails or is unreachable.
 */
public class ExternalServiceException extends BaseBusinessException {

    public ExternalServiceException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.SERVICE_UNAVAILABLE, errorCode, message, remediationHint);
    }

    public ExternalServiceException(HttpStatus status, String errorCode, String message, String remediationHint) {
        super(status, errorCode, message, remediationHint);
    }
}
