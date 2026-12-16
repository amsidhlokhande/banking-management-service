package com.amsidh.mvc.keymanager.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @Value("${spring.application.name:key-manager-service}")
    private String serviceName;

    @ExceptionHandler(AuthSecurityException.class)
    public ResponseEntity<CommonErrorResponse> handleAuthSecurity(AuthSecurityException ex, HttpServletRequest request) {
        return buildResponse(ex.getStatus(), ex.getErrorCode(), ex.getMessage(),
                ex.getRemediationHint(), null, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<CommonErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.FORBIDDEN, "ERR_FORBIDDEN",
                "Insufficient permissions to access this security resource.",
                "Verify required roles/scopes in your access token.", null, request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<CommonErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<CommonErrorResponse.FieldViolation> violations = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(err -> CommonErrorResponse.FieldViolation.builder()
                        .field(err.getField())
                        .rejectedValue("***")
                        .reason(err.getDefaultMessage())
                        .build())
                .toList();
        return buildResponse(HttpStatus.BAD_REQUEST, "ERR_VALIDATION_FAILED",
                "Request validation failed", "Check validationErrors and retry.", violations, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<CommonErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception at path={}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_INTERNAL_SERVER_ERROR",
                "An unexpected error occurred", "Contact support with correlationId.", null, request);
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
