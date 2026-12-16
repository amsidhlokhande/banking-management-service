package com.amsidh.mvc.keymanager.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CommonErrorResponse {
    Instant timestamp;
    int status;
    String error;
    String errorCode;
    String message;
    String service;
    String path;
    String correlationId;
    String remediationHint;
    List<FieldViolation> validationErrors;

    @Value
    @Builder
    public static class FieldViolation {
        String field;
        Object rejectedValue;
        String reason;
    }
}
