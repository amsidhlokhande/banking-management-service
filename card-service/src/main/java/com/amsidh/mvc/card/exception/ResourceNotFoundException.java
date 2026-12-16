package com.amsidh.mvc.card.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested card or linked resource cannot be found (HTTP 404).
 */
public class ResourceNotFoundException extends BaseBusinessException {

    public ResourceNotFoundException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.NOT_FOUND, errorCode, message, remediationHint);
    }
}
