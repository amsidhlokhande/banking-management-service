package com.amsidh.mvc.gateway.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;

/**
 * Standard 8-key error response envelope emitted by gateway fallbacks.
 */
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
}
