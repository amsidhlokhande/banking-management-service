package com.amsidh.mvc.gateway.controller;

import com.amsidh.mvc.gateway.dto.CommonErrorResponse;
import com.amsidh.mvc.gateway.filter.CorrelationIdGatewayFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

/**
 * Provides standardized 8-key fallback responses when downstream circuit breakers trip.
 */
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @Value("${spring.application.name:api-gateway}")
    private String serviceName;

    @RequestMapping("/{targetService}")
    public Mono<ResponseEntity<CommonErrorResponse>> serviceFallback(
            @PathVariable String targetService,
            ServerWebExchange exchange) {
        String correlationId = exchange.getRequest().getHeaders()
                .getFirst(CorrelationIdGatewayFilter.CORRELATION_HEADER);
        if (!StringUtils.hasText(correlationId)) {
            correlationId = UUID.randomUUID().toString();
        }

        CommonErrorResponse error = CommonErrorResponse.builder()
                .timestamp(Instant.now())
                .status(HttpStatus.SERVICE_UNAVAILABLE.value())
                .error(HttpStatus.SERVICE_UNAVAILABLE.name())
                .errorCode("ERR_GATEWAY_DOWNSTREAM_UNAVAILABLE")
                .message("Downstream service '" + targetService + "' is temporarily unavailable.")
                .service(serviceName)
                .path(exchange.getRequest().getPath().value())
                .correlationId(correlationId)
                .remediationHint("Retry shortly or verify downstream pod health.")
                .build();

        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error));
    }
}
