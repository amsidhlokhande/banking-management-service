package com.amsidh.mvc.card.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base exception for all domain and integration errors in card-service.
 */
@Getter
public abstract class BaseBusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;
    private final String remediationHint;

    protected BaseBusinessException(HttpStatus status, String errorCode, String message, String remediationHint) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.remediationHint = remediationHint;
    }
}
