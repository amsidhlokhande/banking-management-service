package com.amsidh.mvc.account.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base class for all predictable domain and validation exceptions in account-service.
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
