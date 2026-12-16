package com.amsidh.mvc.account.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested account or KYC record cannot be found.
 */
public class ResourceNotFoundException extends BaseBusinessException {

    public ResourceNotFoundException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.NOT_FOUND, errorCode, message, remediationHint);
    }
}
