package com.amsidh.mvc.loan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;

import java.time.Instant;

/**
 * Uniform API success envelope matching platform standards.
 */
@Value
@Builder
@Jacksonized
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {
    Instant timestamp;
    int status;
    String message;
    T data;
    String correlationId;

    public static <T> ApiResponse<T> ok(T data, String message) {
        return of(HttpStatus.OK, data, message);
    }

    public static <T> ApiResponse<T> created(T data, String message) {
        return of(HttpStatus.CREATED, data, message);
    }

    private static <T> ApiResponse<T> of(HttpStatus status, T data, String message) {
        return ApiResponse.<T>builder()
                .timestamp(Instant.now())
                .status(status.value())
                .message(message)
                .data(data)
                .correlationId(MDC.get("correlationId"))
                .build();
    }
}
