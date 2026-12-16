package com.amsidh.mvc.account.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a duplicate KYC identity (PAN/email) or duplicate transaction reference is detected.
 */
public class DuplicateRequestException extends BaseBusinessException {

    public DuplicateRequestException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.CONFLICT, errorCode, message, remediationHint);
    }
}
