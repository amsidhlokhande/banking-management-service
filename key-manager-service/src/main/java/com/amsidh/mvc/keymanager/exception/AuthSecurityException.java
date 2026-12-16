package com.amsidh.mvc.keymanager.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class AuthSecurityException extends RuntimeException {
    private final HttpStatus status;
    private final String errorCode;
    private final String remediationHint;

    public AuthSecurityException(HttpStatus status, String errorCode, String message, String remediationHint) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.remediationHint = remediationHint;
    }
}
