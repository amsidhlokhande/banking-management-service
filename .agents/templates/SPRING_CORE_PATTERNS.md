# 🧩 Canonical Java Core Patterns (`com.amsidh.mvc.<service>`)

All Slave Agents (`S2`, `S3`, `S4`) use these exact production patterns so all **100+ microservices** share identical cross-cutting plumbing and coding standards — differing **only** in their domain business implementation.

---

## 1. `filter/TraceabilityMdcFilter.java`
- Inspects `X-Correlation-Id` and Micrometer `Tracer.currentSpan()`.
- Creates correlation/trace MDC attributes when absent.
- Measures request-response execution time (`executionTimeMs`) in milliseconds.
- Injects `X-Correlation-Id` and `X-Trace-Id` into **outgoing HTTP response headers**.

```java
package com.amsidh.mvc.<service>.filter;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@RequiredArgsConstructor
@Slf4j
public class TraceabilityMdcFilter extends OncePerRequestFilter {

    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    public static final String TRACE_HEADER = "X-Trace-Id";
    private final Tracer tracer;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        long startNanos = System.nanoTime();
        String correlationId = request.getHeader(CORRELATION_HEADER);
        if (!StringUtils.hasText(correlationId)) {
            correlationId = UUID.randomUUID().toString();
        }

        Span currentSpan = tracer.currentSpan();
        String traceId = currentSpan != null ? currentSpan.context().traceId() : UUID.randomUUID().toString().replace("-", "");
        String spanId = currentSpan != null ? currentSpan.context().spanId() : "local";

        MDC.put("correlationId", correlationId);
        MDC.put("traceId", traceId);
        MDC.put("spanId", spanId);
        MDC.put("clientIp", request.getRemoteAddr());
        MDC.put("httpMethod", request.getMethod());
        MDC.put("requestUri", request.getRequestURI());

        // Inject traceability headers onto outgoing HTTP response before body commit
        response.setHeader(CORRELATION_HEADER, correlationId);
        response.setHeader(TRACE_HEADER, traceId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            MDC.put("executionTimeMs", String.valueOf(elapsedMs));
            log.info("Completed {} {} -> status={} in {} ms",
                    request.getMethod(), request.getRequestURI(), response.getStatus(), elapsedMs);
            MDC.clear();
        }
    }
}
```

---

## 2. `exception/CommonErrorResponse.java` & `GlobalExceptionHandler.java`
Exact required JSON keys: `timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`.

```java
package com.amsidh.mvc.<service>.exception;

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
```

---

## 3. `config/AsyncAndTracingConfig.java` (Sync, `@Async`, `CompletableFuture`, Multithreading, Messaging)
Guarantees **zero traceId / spanId / correlationId loss** across thread boundaries and outbound clients:

```java
package com.amsidh.mvc.<service>.config;

import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
@EnableAsync
public class AsyncAndTracingConfig {

    @Bean(name = "tracedAsyncExecutor")
    public Executor tracedAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(16);
        executor.setMaxPoolSize(64);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("traced-async-");
        // Propagates BOTH Micrometer OpenTelemetry TraceContext and SLF4J MDC across @Async & CompletableFuture
        executor.setTaskDecorator(new ContextPropagatingTaskDecorator());
        executor.initialize();
        return executor;
    }

    @Bean(name = "tracedExecutorService", destroyMethod = "shutdown")
    public ExecutorService tracedExecutorService() {
        return ContextExecutorService.wrap(
                Executors.newVirtualThreadPerTaskExecutor(),
                ContextSnapshotFactory.builder().build()
        );
    }

    @Bean
    public RestClient observedRestClient(RestClient.Builder builder) {
        // Use HTTP/1.1 connection-pooled JDK HttpClient (avoids unpooled SimpleClientHttpRequestFactory & h2c stalls)
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        // Spring Boot auto-configures ObservationRegistry on injected RestClient.Builder for W3C traceparent
        return builder
                .requestFactory(new JdkClientHttpRequestFactory(httpClient))
                .build();
    }
}
```
> **Rule for `CompletableFuture`**: Always run `CompletableFuture.supplyAsync(() -> ..., tracedAsyncExecutor)` (or `tracedExecutorService`)—NEVER bare `CompletableFuture.supplyAsync(() -> ...)`!
> **Rule for Kafka**: Configure `kafkaTemplate.setObservationEnabled(true)` and `factory.getContainerProperties().setObservationEnabled(true)`.

---

## 4. `util/PiiMaskingUtil.java` (Full & Partial PII Masking)
```java
package com.amsidh.mvc.<service>.util;

import lombok.experimental.UtilityClass;

@UtilityClass
public class PiiMaskingUtil {

    public static String fullMask(String secret) {
        return secret == null ? null : "***MASKED***";
    }

    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***MASKED***";
        }
        int at = email.indexOf('@');
        String prefix = at <= 2 ? "*" : email.substring(0, 2) + "***";
        return prefix + email.substring(at);
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) {
            return "***MASKED***";
        }
        return "*".repeat(Math.max(2, phone.length() - 4)) + phone.substring(phone.length() - 4);
    }

    public static String maskAccountOrCard(String value) {
        if (value == null || value.length() <= 4) {
            return "****";
        }
        return "*".repeat(value.length() - 4) + value.substring(value.length() - 4);
    }
}
```

---

## 5. `config/OpenApiScalarConfig.java`
```java
package com.amsidh.mvc.<service>.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiScalarConfig {

    @Bean
    public OpenAPI serviceOpenApi(@Value("${spring.application.name}") String serviceName) {
        return new OpenAPI()
                .info(new Info()
                        .title(serviceName + " API")
                        .version("v1")
                        .description("Interactive OpenAPI + Scalar API Reference for " + serviceName)
                        .contact(new Contact().name("Platform Architecture Team")));
    }
}
```

---

## 6. `exception/BaseBusinessException.java`, `ResourceNotFoundException.java` & `GlobalExceptionHandler.java`

```java
package com.amsidh.mvc.<service>.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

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
```

```java
package com.amsidh.mvc.<service>.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BaseBusinessException {
    public ResourceNotFoundException(String errorCode, String message, String remediationHint) {
        super(HttpStatus.NOT_FOUND, errorCode, message, remediationHint);
    }
}
```

```java
package com.amsidh.mvc.<service>.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @Value("${spring.application.name}")
    private String serviceName;

    @ExceptionHandler(BaseBusinessException.class)
    public ResponseEntity<CommonErrorResponse> handleBusinessException(
            BaseBusinessException ex, HttpServletRequest request) {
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
                        .rejectedValue(err.getRejectedValue())
                        .reason(err.getDefaultMessage())
                        .build())
                .toList();
        return buildResponse(HttpStatus.BAD_REQUEST, "ERR_VALIDATION_FAILED",
                "Request validation failed", "Check validationErrors and retry.", violations, request);
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<CommonErrorResponse> handleConcurrency(
            ConcurrencyFailureException ex, HttpServletRequest request) {
        return buildResponse(HttpStatus.CONFLICT, "ERR_CONCURRENT_MODIFICATION",
                "Resource was modified concurrently; please retry.",
                "Retry the request with the latest resource state.", null, request);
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
```

---

## 7. `dto/ApiResponse.java` & `entity/BaseAuditEntity.java` + `config/JpaAuditingConfig.java`

```java
package com.amsidh.mvc.<service>.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;
import org.slf4j.MDC;

import java.time.Instant;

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
        return ApiResponse.<T>builder()
                .timestamp(Instant.now())
                .status(200)
                .message(message)
                .data(data)
                .correlationId(MDC.get("correlationId"))
                .build();
    }
}
```

```java
package com.amsidh.mvc.<service>.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
public abstract class BaseAuditEntity {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(name = "created_by", length = 100, updatable = false)
    private String createdBy;

    @LastModifiedBy
    @Column(name = "updated_by", length = 100)
    private String updatedBy;
}
```

```java
package com.amsidh.mvc.<service>.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.Optional;

@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
    @Bean
    public AuditorAware<String> auditorProvider() {
        return () -> Optional.of("system");
    }
}
```

---

## 8. `config/CacheConfig.java` (Short-TTL Caffeine Read Cache)
Use short-TTL Caffeine caching on high-frequency validation/read endpoints (`@Cacheable` on read methods with NO `@Transactional(readOnly = true)`), paired with synchronous `@CacheEvict` on mutations and Kafka status consumers.

```java
package com.amsidh.mvc.<service>.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(15, TimeUnit.SECONDS)
                .maximumSize(10_000));
        return cacheManager;
    }
}
```
