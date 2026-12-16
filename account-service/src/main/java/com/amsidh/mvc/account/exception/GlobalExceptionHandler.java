package com.amsidh.mvc.account.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

/**
 * Global exception translator producing uniform 8-key CommonErrorResponse payloads.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @Value("${spring.application.name:account-service}")
    private String serviceName;

    @ExceptionHandler(BaseBusinessException.class)
    public ResponseEntity<CommonErrorResponse> handleBusinessException(
            BaseBusinessException ex, HttpServletRequest request) {
        log.warn("Business error code={} status={} path={} msg={}",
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
                        .rejectedValue(maskSensitiveRejectedValue(err.getField(), err.getRejectedValue()))
                        .reason(err.getDefaultMessage())
                        .build())
                .toList();
        return buildResponse(HttpStatus.BAD_REQUEST, "ERR_VALIDATION_FAILED",
                "Request validation failed", "Check validationErrors and retry.", violations, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<CommonErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        List<CommonErrorResponse.FieldViolation> violations = ex.getConstraintViolations()
                .stream()
                .map(cv -> CommonErrorResponse.FieldViolation.builder()
                        .field(cv.getPropertyPath().toString())
                        .rejectedValue(cv.getInvalidValue())
                        .reason(cv.getMessage())
                        .build())
                .toList();
        return buildResponse(HttpStatus.BAD_REQUEST, "ERR_VALIDATION_FAILED",
                "Request constraint validation failed", "Check validationErrors and retry.", violations, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<CommonErrorResponse> handleMalformedRequest(
            Exception ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.BAD_REQUEST, "ERR_VALIDATION_FAILED",
                "Malformed or incomplete request payload", "Verify JSON syntax, enum values, and parameters.", null, request);
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<CommonErrorResponse> handleConcurrencyConflict(
            ConcurrencyFailureException ex, HttpServletRequest request) {
        log.warn("Concurrent modification at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.CONFLICT, "ERR_CONCURRENT_MODIFICATION",
                "Concurrent update detected on account; please retry",
                "Retry the request safely with the same idempotent transactionRef.", null, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<CommonErrorResponse> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Forbidden access at path={}: {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.FORBIDDEN, "ERR_FORBIDDEN",
                ex.getMessage(), "Verify required role/ownership permissions.", null, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<CommonErrorResponse> handleUnexpected(
            Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception at path={}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_INTERNAL_SERVER_ERROR",
                "An unexpected error occurred", "Contact support with correlationId.", null, request);
    }

    private ResponseEntity<CommonErrorResponse> buildResponse(
            HttpStatus status, String errorCode, String message, String hint,
            List<CommonErrorResponse.FieldViolation> violations, HttpServletRequest request) {
        String correlationId = MDC.get("correlationId");
        if (!StringUtils.hasText(correlationId)) {
            correlationId = request.getHeader("X-Correlation-Id");
        }
        CommonErrorResponse body = CommonErrorResponse.builder()
                .timestamp(Instant.now())
                .status(status.value())
                .error(status.name())
                .errorCode(errorCode)
                .message(message)
                .service(serviceName)
                .path(request.getRequestURI())
                .correlationId(correlationId)
                .remediationHint(hint)
                .validationErrors(violations)
                .build();
        return ResponseEntity.status(status).body(body);
    }

    private Object maskSensitiveRejectedValue(String field, Object rejectedValue) {
        if (rejectedValue == null || field == null) {
            return rejectedValue;
        }
        String lower = field.toLowerCase();
        if (lower.contains("pan") || lower.contains("aadhaar") || lower.contains("password") || lower.contains("token")) {
            return "***MASKED***";
        }
        return rejectedValue;
    }
}
