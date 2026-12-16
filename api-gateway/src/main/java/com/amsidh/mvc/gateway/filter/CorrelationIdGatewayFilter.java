package com.amsidh.mvc.gateway.filter;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Reactive global filter ensuring X-Correlation-Id and X-Trace-Id propagate
 * cleanly across Spring Cloud Gateway into downstream microservices and back.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CorrelationIdGatewayFilter implements GlobalFilter, Ordered {

    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    public static final String TRACE_HEADER = "X-Trace-Id";

    private final Tracer tracer;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startNanos = System.nanoTime();
        String existingCorrelation = exchange.getRequest().getHeaders().getFirst(CORRELATION_HEADER);
        String correlationId = StringUtils.hasText(existingCorrelation)
                ? existingCorrelation
                : UUID.randomUUID().toString();

        Span currentSpan = tracer.currentSpan();
        String traceId = currentSpan != null ? currentSpan.context().traceId() : "";
        String spanId = currentSpan != null ? currentSpan.context().spanId() : "";

        // Always expose a mutable HttpHeaders copy so downstream Gateway filters (e.g. CircuitBreaker fallback)
        // never hit ReadOnlyHttpHeaders UnsupportedOperationException after Spring Security WebFilterChainProxy.
        ServerHttpRequest targetRequest = new ServerHttpRequestDecorator(exchange.getRequest()) {
            @Override
            public HttpHeaders getHeaders() {
                HttpHeaders copy = new HttpHeaders();
                copy.putAll(super.getHeaders());
                copy.set(CORRELATION_HEADER, correlationId);
                return copy;
            }
        };

        exchange.getResponse().getHeaders().set(CORRELATION_HEADER, correlationId);
        if (StringUtils.hasText(traceId)) {
            exchange.getResponse().getHeaders().set(TRACE_HEADER, traceId);
        }

        String method = exchange.getRequest().getMethod().name();
        String path = exchange.getRequest().getURI().getRawPath();
        String clientIp = exchange.getRequest().getRemoteAddress() != null
                ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                : "unknown";

        return chain.filter(exchange.mutate().request(targetRequest).build())
                .doFinally(signalType -> {
                    long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
                    int statusCode = exchange.getResponse().getStatusCode() != null
                            ? exchange.getResponse().getStatusCode().value()
                            : 200;
                    try {
                        MDC.put("correlationId", correlationId);
                        MDC.put("traceId", traceId);
                        MDC.put("spanId", spanId);
                        MDC.put("clientIp", clientIp);
                        MDC.put("httpMethod", method);
                        MDC.put("requestUri", path);
                        MDC.put("executionTimeMs", String.valueOf(elapsedMs));
                        log.info("Gateway routed {} {} -> status={} in {} ms",
                                method, path, statusCode, elapsedMs);
                    } finally {
                        MDC.clear();
                    }
                });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
