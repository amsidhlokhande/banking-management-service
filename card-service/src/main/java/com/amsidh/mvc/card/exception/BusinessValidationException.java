package com.amsidh.mvc.card.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a domain invariant, card state transition, or limit policy is violated.
 */
public class BusinessValidationException extends BaseBusinessException {

    public BusinessValidationException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, errorCode, message, remediationHint);
    }

    public BusinessValidationException(HttpStatus status, String errorCode, String message, String remediationHint) {
        super(status, errorCode, message, remediationHint);
    }
}
