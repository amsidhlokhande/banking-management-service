# 🚪 Declarative Spring Cloud API Gateway Templates (`Port 8080` Single Entry)

Used by **Slave S9 (`slaves/S9_API_GATEWAY_AGENT.md`)** whenever **Master 1** provisions a unified edge gateway (`api-gateway`) or registers routes for a new microservice.

---

## 1. Gateway `pom.xml` Essentials (Reactive Netty + LoadBalancer + OTel + Jib)

> **CRITICAL**: Spring Cloud Gateway runs on **WebFlux / Reactor Netty**. Do **NOT** include `spring-boot-starter-web` (Servlet/Tomcat) or `spring-boot-starter-data-jpa` in the gateway `pom.xml`.

```xml
<dependencies>
    <!-- Reactive Declarative API Gateway -->
    <dependency>
        <groupId>org.springframework.cloud</groupId>
        <artifactId>spring-cloud-starter-gateway</artifactId>
    </dependency>
    <!-- Client-Side Load Balancing (supports lb://<service> & K8s Discovery/DNS) -->
    <dependency>
        <groupId>org.springframework.cloud</groupId>
        <artifactId>spring-cloud-starter-loadbalancer</artifactId>
    </dependency>
    <!-- Reactive Circuit Breaker & Fallback -->
    <dependency>
        <groupId>org.springframework.cloud</groupId>
        <artifactId>spring-cloud-starter-circuitbreaker-reactor-resilience4j</artifactId>
    </dependency>

    <!-- Actuator, Micrometer OTel Tracing & Structured JSON Logging -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-actuator</artifactId>
    </dependency>
    <dependency>
        <groupId>io.micrometer</groupId>
        <artifactId>micrometer-tracing-bridge-otel</artifactId>
    </dependency>
    <dependency>
        <groupId>io.opentelemetry</groupId>
        <artifactId>opentelemetry-exporter-otlp</artifactId>
    </dependency>
    <dependency>
        <groupId>net.logstash.logback</groupId>
        <artifactId>logstash-logback-encoder</artifactId>
        <version>${logstash-logback.version}</version>
    </dependency>
</dependencies>
```

---

## 2. Declarative `src/main/resources/application.yaml` (Single Entry `:8080` + Context Paths)

Clients call **only `http://<gateway-host>:8080`** using uniform context paths — downstream service URLs and ports (`8081`, `8082`, `8083`, etc.) are completely hidden behind environment variables and YAML route rules:

```yaml
server:
  port: ${SERVER_PORT:8080}
  shutdown: graceful

spring:
  application:
    name: ${SERVICE_NAME:api-gateway}
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:dev}
  main:
    web-application-type: reactive
  cloud:
    gateway:
      # Prevent indefinite Reactor Netty HTTP/1.1 keep-alive pinning to a single backend Pod
      httpclient:
        connect-timeout: 3000
        response-timeout: 15s
        pool:
          type: elastic
          max-idle-time: 30s
          max-life-time: 60s
      # Cross-origin browser support (Portal / Frontend apps)
      globalcors:
        corsConfigurations:
          '[/**]':
            allowedOriginPatterns: "*"
            allowedMethods: ["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"]
            allowedHeaders: "*"
            exposedHeaders: ["X-Correlation-Id", "X-Trace-Id"]
      # Applied to every downstream route automatically (keep Retry inside route filters only if CircuitBreaker fallback is not used)
      default-filters:
        - DedupeResponseHeader=Access-Control-Allow-Credentials Access-Control-Allow-Origin
      # Declarative Route Catalog (Context Path Prefix: /banking/**)
      routes:
        # 1) Account Microservice (handles /banking/api/v1/accounts/** and /banking/api/v1/kyc/**)
        - id: account-service
          uri: ${ACCOUNT_SERVICE_URL:http://localhost:8081}
          predicates:
            - Path=/banking/api/v1/accounts/**,/banking/api/v1/kyc/**
          filters:
            - StripPrefix=1
            - name: CircuitBreaker
              args:
                name: accountServiceCb
                fallbackUri: forward:/fallback/account-service

        # 2) Loan Microservice (handles /banking/api/v1/loans/**)
        - id: loan-service
          uri: ${LOAN_SERVICE_URL:http://localhost:8082}
          predicates:
            - Path=/banking/api/v1/loans/**
          filters:
            - StripPrefix=1
            - name: CircuitBreaker
              args:
                name: loanServiceCb
                fallbackUri: forward:/fallback/loan-service

        # 3) Card Microservice (handles /banking/api/v1/cards/**)
        - id: card-service
          uri: ${CARD_SERVICE_URL:http://localhost:8083}
          predicates:
            - Path=/banking/api/v1/cards/**
          filters:
            - StripPrefix=1
            - name: CircuitBreaker
              args:
                name: cardServiceCb
                fallbackUri: forward:/fallback/card-service

        # 4) Unified OpenAPI & Scalar Docs Proxy (/banking/docs/<service>/scalar & /v3/api-docs)
        - id: service-openapi-docs
          uri: ${ACCOUNT_SERVICE_URL:http://localhost:8081}
          predicates:
            - Path=/banking/docs/account-service/**
          filters:
            - RemoveRequestHeader=Accept-Encoding
            - RewritePath=/banking/docs/account-service/(?<segment>.*), /$\{segment}
            - name: DocsProxyRewrite
              args:
                docsBasePath: /banking/docs/account-service
                apiBasePath: /banking

# Actuator + OTel Tracing
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus,gateway
  endpoint:
    health:
      show-details: when_authorized
      probes:
        enabled: true
  tracing:
    sampling:
      probability: ${OTEL_TRACING_PROBABILITY:1.0}
  otlp:
    tracing:
      endpoint: ${OTEL_EXPORTER_OTLP_ENDPOINT:http://localhost:4318/v1/traces}
```

> **How to Add New Endpoints or Services Without Touching Java Code**:
> - **Add endpoints to an existing service** (e.g., `/api/v1/statements/**` on `account-service`): append `,/banking/api/v1/statements/**` to `predicates: Path=...` under `id: account-service` (or pass through `/banking/accounts/**` directly if you keep a single service wildcard).
> - **Onboard a brand-new microservice** (e.g., `notification-service` on `:8084`): copy one `- id:` YAML block, set `uri: ${NOTIFICATION_SERVICE_URL:http://localhost:8084}`, and add `NOTIFICATION_SERVICE_URL` to Kubernetes ConfigMap / `.env`.

---

## 3. Multi-Environment Downstream URLs (`application-k8s.yaml` & `lb://` Option)

### Option A: Kubernetes `ClusterIP` + Short Netty Connection Lifetime (`max-life-time: 60s`)
```yaml
# application-k8s.yaml (uses Kubernetes DNS backed by kube-proxy across ready pods)
ACCOUNT_SERVICE_URL: http://account-service.banking-platform.svc.cluster.local:8081
LOAN_SERVICE_URL: http://loan-service.banking-platform.svc.cluster.local:8082
CARD_SERVICE_URL: http://card-service.banking-platform.svc.cluster.local:8083
```

### Option B: Client-Side L7 Round-Robin (`lb://<service-id>` with Spring Cloud LoadBalancer)
When running multi-instance services behind Kubernetes **Headless Services (`clusterIP: None`)** or `SimpleDiscoveryClient` / Eureka / Consul, switch route URIs to `lb://`:
```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: account-service
          uri: lb://account-service
          predicates:
            - Path=/banking/api/v1/accounts/**
          filters:
            - StripPrefix=1
    discovery:
      client:
        simple:
          instances:
            account-service:
              - uri: http://10.1.0.11:8081
              - uri: http://10.1.0.12:8081
```

---

## 4. Minimal Reactive Plumbing (`CorrelationIdGatewayFilter.java` & `FallbackController.java`)

```java
package com.amsidh.mvc.gateway.filter;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CorrelationIdGatewayFilter implements GlobalFilter, Ordered {

    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    public static final String TRACE_HEADER = "X-Trace-Id";
    private final Tracer tracer;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String existing = exchange.getRequest().getHeaders().getFirst(CORRELATION_HEADER);
        String correlationId = StringUtils.hasText(existing) ? existing : UUID.randomUUID().toString();

        Span currentSpan = tracer.currentSpan();
        String traceId = currentSpan != null ? currentSpan.context().traceId() : "";

        ServerHttpRequest mutatedRequest = new org.springframework.http.server.reactive.ServerHttpRequestDecorator(exchange.getRequest()) {
            @Override
            public org.springframework.http.HttpHeaders getHeaders() {
                org.springframework.http.HttpHeaders copy = new org.springframework.http.HttpHeaders();
                copy.putAll(super.getHeaders());
                copy.set(CORRELATION_HEADER, correlationId);
                return copy;
            }
        };

        exchange.getResponse().getHeaders().set(CORRELATION_HEADER, correlationId);
        if (StringUtils.hasText(traceId)) {
            exchange.getResponse().getHeaders().set(TRACE_HEADER, traceId);
        }

        MDC.put("correlationId", correlationId);
        return chain.filter(exchange.mutate().request(mutatedRequest).build())
                .doFinally(signal -> MDC.remove("correlationId"));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
```
