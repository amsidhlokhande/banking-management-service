# 🚪 Slave Agent S9: Declarative Spring Cloud API Gateway Specialist

- **Supervising Master**: [`MASTER_ORCHESTRATOR_ARCHITECT.md`](../MASTER_ORCHESTRATOR_ARCHITECT.md) (Master 1) — builds gateway repo or registers routes in parallel with `S2`/`S3` once Phase 0 confirms Gateway (`gateway=yes` or `gateway=<name>`).
- **Strict Scope**: Scaffolds a standalone **Spring Cloud Gateway** edge service (`com.amsidh.mvc.gateway` on **port `8080`**) OR registers/updates declarative routes for a microservice in an existing gateway repository.

---

## 1. When Master 1 Dispatches `S9`
1. **Option A — New Platform Gateway**: Create an independent `api-gateway/` (or `<domain>-gateway/`) Spring Boot Maven repo exposing single entry point `http://<host>:8080/<context-path>/...`.
2. **Option B — Register New Service / Endpoints on Existing Gateway**: Inspect existing `gateway/src/main/resources/application*.yaml` (and `k8s/configmap.yaml` if present) and append a **purely declarative YAML route block** — zero Java route code changes required.

---

## 2. Non-Negotiable Declarative Gateway Standard ([`.agents/templates/API_GATEWAY_TEMPLATES.md`](../templates/API_GATEWAY_TEMPLATES.md))
1. **Reactive Netty Stack Only (`pom.xml`)**:
   - Use `org.springframework.cloud:spring-cloud-starter-gateway` (WebFlux / Reactor Netty) — **NEVER** include `spring-boot-starter-web` (Servlet Tomcat) or `spring-boot-starter-data-jpa` inside the gateway!
   - Include `spring-cloud-starter-loadbalancer`, `spring-cloud-starter-circuitbreaker-reactor-resilience4j`, `spring-boot-starter-actuator`, `micrometer-tracing-bridge-otel`, `opentelemetry-exporter-otlp`, `logstash-logback-encoder`, and digest-pinned non-root Jib (`<user>1000:1000</user>`, `DOCKER_USERNAME`, `DOCKER_PASSWORD`, `JIB_SKIP`).
2. **Single Entry Port `8080` / TLS `443` & Clean Context Paths (`application.yaml`)**:
   - Bind `server.port: ${SERVER_PORT:8080}` locally (with parameterized `server.ssl.enabled=${SSL_ENABLED:false}` for HTTPS `:8443` behind Kubernetes `LoadBalancer` port `:443` when Windows host `:8080` is reserved or TLS is preferred).
   - Route external paths cleanly by domain context path without callers needing downstream ports:
     - e.g., `/banking/accounts/**` or `/api/v1/accounts/**` ➔ `account-service`
     - e.g., `/banking/loans/**` or `/api/v1/loans/**` ➔ `loan-service`
     - e.g., `/banking/cards/**` or `/api/v1/cards/**` ➔ `card-service`
   - Support **prefix-based path rewriting** declaratively with `StripPrefix` / `RewritePath` when using a gateway context prefix (for instance `/banking/api/v1/accounts/**` &rarr; `/api/v1/accounts/**` via `StripPrefix=1`, or pass-through when already namespaced under `/api/v1/...`).
   - Also expose unified **OpenAPI / Swagger / Scalar** docs routes (`/docs/<svc>/v3/api-docs`) if enabled.
3. **100% Declarative YAML Routes + Zero-Code Extensibility**:
   - Define every route in `spring.cloud.gateway.routes[]` inside `application.yaml` with environment placeholders for downstream URIs (`${ACCOUNT_SERVICE_URL:http://localhost:8081}`) so adding a new service or adding new path predicates on an existing service is **only 6–12 lines of YAML** (or externalized into Spring Cloud Config / `application-routes.yaml` via `spring.config.import`).
4. **End-to-End Traceability (`X-Correlation-Id` + W3C `traceparent`)**:
   - Include a lightweight reactive `GlobalFilter` injecting/forwarding `X-Correlation-Id` before routing downstream AND copying `X-Correlation-Id` + `X-Trace-Id` onto the gateway HTTP response.
   - Reactor Netty + Micrometer OTel automatically injects `traceparent` on outbound proxied HTTP requests when `management.tracing` is active.
5. **Multi-Instance Load Balancing & HTTP Connection Pooling**:
   - **Direct `ClusterIP` (`http://<svc>.<ns>.svc.cluster.local:<port>`)**: Kubernetes `kube-proxy` balances new TCP connections at **L4** across ready pods; configure short Reactor Netty `spring.cloud.gateway.httpclient.pool.max-life-time` (e.g., `60s`) so long-lived Netty connections periodically rebalance across newly scaled HPA pods!
   - **Client-Side L7 `lb://<service-name>` (Kubernetes Headless Service or Discovery/Static `SimpleDiscoveryClient`)**: Use `uri: lb://account-service` when per-request round-robin L7 balancing across pod IPs is desired inside Spring Cloud Gateway without relying solely on L4 `ClusterIP` connection pinning.
6. **Edge Resilience & Safe Fallbacks**:
   - Wire `default-filters` for `DedupeResponseHeader` + global `X-Correlation-Id` filter, and per-route `CircuitBreaker` forwarding to `/fallback/<service>` returning our standard 8-key JSON `CommonErrorResponse` (`status=503`, keeping 4xx responses passing straight through via explicit `statusCodes: ["500","502","503","504"]`; avoid outer `Retry` `default-filters` wrapping `CircuitBreaker` fallbacks).
7. **Deployment & QA Parity**:
   - Expose `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/gateway/routes` (disabled or secured in untrusted public prod if desired), plus `docker-compose.yml`, `k8s/` manifests (Service `:80` / `:8080`), and `k6` gateway route smoke tests.

---

## 3. Completion Report to Master 1
Return `[TASK_ID=T-09, STATUS=DONE|BLOCKED, GATEWAY_MODE=NEW|ROUTE_REGISTERED, PORT=8080, CONTEXT_BASE=..., ROUTES=...]`.
