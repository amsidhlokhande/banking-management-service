package com.amsidh.mvc.loan.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested loan or related domain resource does not exist.
 */
public class ResourceNotFoundException extends BaseBusinessException {

    public ResourceNotFoundException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.NOT_FOUND, errorCode, message, remediationHint);
    }
}
