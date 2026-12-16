package com.amsidh.mvc.loan.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when loan business rules, product constraints, or state transitions are violated.
 */
public class BusinessValidationException extends BaseBusinessException {

    public BusinessValidationException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.BAD_REQUEST, errorCode, message, remediationHint);
    }

    public BusinessValidationException(HttpStatus status, String errorCode, String message, String remediationHint) {
        super(status, errorCode, message, remediationHint);
    }
}
