package com.amsidh.mvc.account.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;
import org.slf4j.MDC;

import java.time.Instant;

/**
 * Standardized API response wrapper carrying correlationId for traceability.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {
    Instant timestamp;
    int status;
    String message;
    T data;
    String correlationId;

    public static <T> ApiResponse<T> ok(T data, String message) {
        return of(200, data, message);
    }

    public static <T> ApiResponse<T> created(T data, String message) {
        return of(201, data, message);
    }

    public static <T> ApiResponse<T> of(int status, T data, String message) {
        return ApiResponse.<T>builder()
                .timestamp(Instant.now())
                .status(status)
                .message(message)
                .data(data)
                .correlationId(MDC.get("correlationId"))
                .build();
    }
}
