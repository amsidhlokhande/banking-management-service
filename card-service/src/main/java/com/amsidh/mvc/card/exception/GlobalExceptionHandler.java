package com.amsidh.mvc.card.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.List;

/**
 * Translates domain, validation, and unexpected exceptions into the standard 8-key CommonErrorResponse.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @Value("${spring.application.name:card-service}")
    private String serviceName;

    @ExceptionHandler(BaseBusinessException.class)
    public ResponseEntity<CommonErrorResponse> handleBusinessException(
            BaseBusinessException ex, HttpServletRequest request) {
        log.warn("Business error code={} status={} path={} message={}",
                ex.getErrorCode(), ex.getStatus().value(), request.getRequestURI(), ex.getMessage());
        return buildResponse(ex.getStatus(), ex.getErrorCode(), ex.getMessage(),
                ex.getRemediationHint(), null, request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<CommonErrorResponse> handleValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<CommonErrorResponse.FieldViolation> violations = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(err -> CommonErrorResponse.FieldViolation.builder()
                        .field(err.getField())
                        .rejectedValue(maskIfSensitive(err.getField(), err.getRejectedValue()))
                        .reason(err.getDefaultMessage())
                        .build())
                .toList();
        return buildResponse(HttpStatus.BAD_REQUEST, "ERR_CARD_VALIDATION_FAILED",
                "Request validation failed", "Check validationErrors and retry.", violations, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<CommonErrorResponse> handleMalformedPayload(
            Exception ex, HttpServletRequest request) {
        log.warn("Malformed request at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST, "ERR_CARD_VALIDATION_FAILED",
                "Invalid or malformed request parameter or payload",
                "Verify request JSON types and enum values.", null, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<CommonErrorResponse> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Access denied path={} message={}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.FORBIDDEN, "ERR_FORBIDDEN", ex.getMessage(),
                "Verify your assigned role and card customer ownership.", null, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<CommonErrorResponse> handleUnexpected(
            Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception at path={}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_INTERNAL_SERVER_ERROR",
                "An unexpected error occurred", "Contact support with correlationId.", null, request);
    }

    private Object maskIfSensitive(String field, Object value) {
        if (value == null) {
            return null;
        }
        String lower = field.toLowerCase();
        if (lower.contains("pin") || lower.contains("cvv") || lower.contains("secret") || lower.contains("token")) {
            return "***MASKED***";
        }
        return value;
    }

    private ResponseEntity<CommonErrorResponse> buildResponse(
            HttpStatus status, String errorCode, String message, String hint,
            List<CommonErrorResponse.FieldViolation> violations, HttpServletRequest request) {
        CommonErrorResponse body = CommonErrorResponse.builder()
                .timestamp(Instant.now())
                .status(status.value())
                .error(status.name())
                .errorCode(errorCode)
                .message(message)
                .service(serviceName)
                .path(request.getRequestURI())
                .correlationId(MDC.get("correlationId"))
                .remediationHint(hint)
                .validationErrors(violations)
                .build();
        return ResponseEntity.status(status).body(body);
    }
}
