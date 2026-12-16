package com.amsidh.mvc.card.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.MDC;

import java.time.Instant;

/**
 * Standard API response envelope returned by REST endpoints.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        Instant timestamp,
        int status,
        String message,
        T data,
        String correlationId
) {
    public static <T> ApiResponse<T> ok(T data, String message) {
        return of(200, data, message);
    }

    public static <T> ApiResponse<T> created(T data, String message) {
        return of(201, data, message);
    }

    public static <T> ApiResponse<T> of(int status, T data, String message) {
        return new ApiResponse<>(
                Instant.now(),
                status,
                message,
                data,
                MDC.get("correlationId")
        );
    }
}
