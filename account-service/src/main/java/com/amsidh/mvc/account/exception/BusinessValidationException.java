package com.amsidh.mvc.account.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when domain rules (minimum balance, overdraft, dormancy, or KYC state transitions) fail.
 */
public class BusinessValidationException extends BaseBusinessException {

    public BusinessValidationException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.BAD_REQUEST, errorCode, message, remediationHint);
    }

    public BusinessValidationException(HttpStatus status, String errorCode, String message, String remediationHint) {
        super(status, errorCode, message, remediationHint);
    }
}
