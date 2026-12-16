package com.amsidh.mvc.loan.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base domain exception carrying HTTP status, standardized error code, and remediation hint.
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
