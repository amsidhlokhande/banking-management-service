# ☕ Non-Negotiable Standard: 100+ Java Spring Boot Microservices Blueprint

> **MANDATE**: Whenever `.agents/` is copied into a new or existing Java Spring Boot microservice repository, **ALL Masters and ALL Slave Agents** MUST enforce every rule in this specification **by default**, wrapping the user's core business requirement inside this uniform enterprise foundation.

---

## 1. Canonical Parent Package & Layered Directory Tree

- **Mandatory Base Package**: `com.amsidh.mvc.<service_subpackage>` (e.g., `com.amsidh.mvc.order`, `com.amsidh.mvc.payment`, `com.amsidh.mvc.inventory`)
- **NEVER** create classes outside `com.amsidh.mvc` unless explicitly overridden by the user.

```text
<service-name>/
├── pom.xml                                        # Java 21, Spring Boot 3.3+, Scalar OpenAPI, Actuator, DevTools, Lombok, OTel, Jib
├── .env.example                                   # Safe documented defaults (including DOCKER_USERNAME, DOCKER_PASSWORD, JIB_SKIP)
├── docker-compose.yml                             # Local full-stack container orchestration with healthchecks
├── k8s/                                           # Kubernetes Deployment, Service, ConfigMap, Secret, HPA manifests
├── gcloud/                                        # Cloud Run / GKE / Artifact Registry / Cloud SQL deployment scripts & manifests
├── scripts/                                       # Windows PowerShell local runner, Jib build/push, K8s & GCloud helpers
├── docs/
│   ├── PROJECT_CHARTER.md                         # Locked intake decisions & business requirements
│   ├── ARCHITECTURE.md                            # HLD, LLD, ERD & resilience policies
│   ├── SERVICE_GUIDE.md                           # Step-by-step manual with Windows, Docker Compose, K8s & GCloud setup guides
│   ├── API_CATALOG.md                             # Endpoint contracts, payloads, error codes, cURL/PowerShell samples
│   └── ARCHITECTURE_PORTAL.html                   # Interactive Boardroom HTML Portal (Top Search + Animated Block/Sequence/DFD)
├── README.md                                      # Executive overview + Windows, Docker Compose, K8s & GCloud quick setup + /docs links
└── src/
    ├── main/
    │   ├── java/com/amsidh/mvc/<service>/
    │   │   ├── <ServiceName>Application.java      # @EnableAsync, SpringBootApplication root
    │   │   ├── client/                            # ALL external HTTP/Feign/RestClient/WebClient client beans & DTO integrations
    │   │   ├── config/                            # ALL @Configuration beans (OpenAPI Scalar, Async/CompletableFuture OTel Executor, Redis/Kafka, RestClient)
    │   │   ├── controller/                        # @RestController endpoints ONLY (delegates strictly to service/, zero DB calls)
    │   │   ├── dto/                               # Immutable Request/Response DTOs, ApiResponse<T>, PageResponse<T>
    │   │   ├── entity/                            # JPA @Entity classes & BaseAuditEntity (createdAt, updatedAt, createdBy, updatedBy)
    │   │   ├── exception/                         # @RestControllerAdvice GlobalExceptionHandler, CommonErrorResponse, custom exceptions
    │   │   ├── filter/                            # TraceabilityMdcFilter (traceId/correlationId check/gen, executionTimeMs, response header injection)
    │   │   ├── messaging/                         # (If async broker used) Kafka/RabbitMQ producers, listeners, Outbox relay with trace propagation
    │   │   ├── repository/                        # Spring Data JPA / Outbox / Redis repositories
    │   │   ├── service/                           # Service interfaces
    │   │   │   └── impl/                          # Business logic & transaction boundaries (NO @Transactional on pure cache reads!)
    │   │   └── util/                              # PII masking helper, constants, mappers, pure helper functions
    │   └── resources/
    │       ├── logback-spring.xml                 # JSON logging (uat/prod/docker/k8s) + TEXT console (dev/local/test) + Full/Partial PII masking
    │       ├── application.yaml                   # Shared config, OpenAPI Scalar (/v3/api-docs + /scalar), Actuator, Micrometer OTel sampling
    │       ├── application-dev.yaml               # Local Windows dev defaults
    │       ├── application-uat.yaml               # UAT environment overrides
    │       └── application-prod.yaml              # Production hardened overrides
    └── test/
        ├── java/com/amsidh/mvc/<service>/         # JUnit 5 + Mockito unit tests, MockMvc/WebTestClient integration tests, Trace & PII tests
        └── resources/
            └── application-test.yaml              # Isolated H2/Testcontainers test configuration
```

---

## 2. Mandatory Cross-Cutting Concerns (Must Be Present in Every Service)

### 2.1 Filter Package (`com.amsidh.mvc.<service>.filter`)
`TraceabilityMdcFilter` (`OncePerRequestFilter`, `@Order(Ordered.HIGHEST_PRECEDENCE + 1)`):
1. Checks inbound headers (`X-Correlation-Id`, `X-Request-Id`, `traceparent`, `Accept-Language`) and active Micrometer `Tracer` `traceId` / `spanId`.
2. If `correlationId` is missing, generates a UUID; if `traceId`/`spanId` is absent outside instrumented context, generates or reads from Micrometer `Tracer.currentSpan()`.
3. Populates SLF4J `MDC` (`correlationId`, `traceId`, `spanId`, `clientIp`, `httpMethod`, `requestUri`).
4. Measures exact request-response duration in milliseconds (`executionTimeMs`) and logs structured completion (`INFO`).
5. **Injects `X-Correlation-Id` and `X-Trace-Id` into outgoing HTTP response headers** BEFORE writing/committing the response, and clears custom `MDC` keys cleanly in `finally`.

### 2.2 Exception Handling Package (`com.amsidh.mvc.<service>.exception`)
- `CommonErrorResponse` DTO MUST contain these exact JSON attributes (matching `.agents/templates/CommonErrorResponseDto.json`):
  - `timestamp` (ISO-8601 UTC)
  - `status` (HTTP status int)
  - `error` (HTTP reason / enum code)
  - `errorCode` (domain/system error code, e.g. `ERR_RESOURCE_NOT_FOUND`)
  - `message` (safe customer/localized message)
  - `service` (`spring.application.name`)
  - `path` (request URI)
  - `correlationId` (from MDC / trace context)
  - Optional: `remediationHint`, `validationErrors`
- Includes `@RestControllerAdvice` `GlobalExceptionHandler` + custom domain exceptions (`ResourceNotFoundException`, `BusinessValidationException`, `DuplicateRequestException`, `ExternalServiceException`).

### 2.3 JSON Logging & Full/Partial PII Masking (`logback-spring.xml` + `util/`)
- Uses `logstash-logback-encoder` (`LoggingEventCompositeJsonEncoder`) for `uat`, `prod`, `docker`, `k8s` profiles and colored pattern console for `dev`, `local`, `test`.
- **Full PII Masking** (`***MASKED***`): `password`, `passcode`, `secret`, `token`, `accessToken`, `refreshToken`, `authorization`, `apiKey`, `privateKey`, `cvv`, `pin`.
- **Partial PII Masking** (keeps masked prefix/suffix for auditability without exposing sensitive identity):
  - Email (`john.doe@company.com` ➔ `jo***@company.com`)
  - Phone (`+919876543210` ➔ `+91******3210`)
  - Card / Account / Government IDs (`1234567890123456` ➔ `************3456`, PAN `ABCDE1234F` ➔ `AB*****34F`)
- Enforced via **both** Logback converter/regex masking in `logback-spring.xml` AND a `PiiMaskingUtil` used before logging DTO payloads.

### 2.4 OpenAPI + Scalar UI, Actuator, DevTools & Lombok
- **OpenAPI + Scalar**: `org.springdoc:springdoc-openapi-starter-webmvc-api` + `com.scalar.maven:scalar-webmvc` (or WebFlux variants), serving `/v3/api-docs` and interactive **Scalar API Reference** at `/scalar`.
- **Actuator**: `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus`.
- **DevTools**: `org.springframework.boot:spring-boot-devtools` (`scope=runtime`, `optional=true`), excluded in repackaged fat JAR / Jib container.
- **Lombok**: `org.projectlombok:lombok` with `maven-compiler-plugin` annotation processor path and excluded in `spring-boot-maven-plugin`.

### 2.5 End-to-End Traceability Across ALL Execution Models (Micrometer + OpenTelemetry)
Every service uses `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp` + `io.micrometer:context-propagation`:
1. **Sync HTTP Calls**: Spring MVC/WebFlux + `RestClient` / `WebClient` / `OpenFeign` built via Spring-managed builders (`RestClient.Builder`, `WebClient.Builder`) in `config/` + `client/` so `traceparent` + `X-Correlation-Id` auto-propagate.
2. **`@Async` Methods**: `ThreadPoolTaskExecutor` configured in `config/` with `ContextPropagatingTaskDecorator` (plus fallback `MdcTaskDecorator`) so `traceId`, `spanId`, `correlationId` never drop.
3. **`CompletableFuture` Flows**: All `CompletableFuture.supplyAsync(..., tracedExecutor)` / `runAsync(..., tracedExecutor)` MUST pass the Spring-managed Micrometer context-propagating `Executor` bean (never bare `ForkJoinPool.commonPool()`!).
4. **Multithreading & Concurrent Requests**: Any custom `ExecutorService` MUST be wrapped with `ContextExecutorService.wrap(delegate, ContextSnapshotFactory.builder().build())` (`io.micrometer.context`), so worker threads inherit both OpenTelemetry `TraceContext` and SLF4J `MDC`.
5. **Messaging (Kafka / RabbitMQ)**: Enable `observationEnabled = true` on `KafkaTemplate` & `ConcurrentKafkaListenerContainerFactory` (`ContainerProperties`), propagating W3C `traceparent` and `X-Correlation-Id` across producer ➔ broker ➔ consumer headers.

### 2.6 Jib Maven Plugin (`com.google.cloud.tools:jib-maven-plugin`)
Every service `pom.xml` (or corporate parent POM) MUST configure Jib with environment-driven auth & toggle:
- Credentials read strictly from environment variables: `${env.DOCKER_USERNAME}` and `${env.DOCKER_PASSWORD}` (never hardcoded!).
- Skip toggle controllable via **environment variable `JIB_SKIP`** or Maven property **`-Djib.skip=true|false`** (`<jib.skip>${env.JIB_SKIP}</jib.skip>` or `<skip>${jib.skip}</skip>` + `env.JIB_SKIP` profile/property mapping so setting `JIB_SKIP=true` disables Jib builds cleanly!).
- Profiles: `docker-local` (`jib:dockerBuild`) and `docker-push` (`jib:build` to Docker Hub).

### 2.7 Mandatory 4-Environment Setup Documentation (`README.md` + `/docs`)
Every microservice MUST ship with:
- `README.md`
- `docs/ARCHITECTURE_PORTAL.html` (Top Search `Ctrl+K`, Moving Block/Sequence/DFD SVG Animations, Boardroom "What, Not How" presentation)
- `docs/SERVICE_GUIDE.md` & `docs/API_CATALOG.md`
All containing step-by-step runbooks for all **4 environments**:
1. **Local Windows Setup** (`PowerShell`, env vars, Maven, `/scalar` & `/actuator/health`)
2. **Docker Compose Setup** (`docker-compose.yml` + `JIB_SKIP=false`)
3. **Kubernetes Setup** (`k8s/` + probes + HPA)
4. **Google Cloud (GCloud) Setup** (`gcloud` CLI, Artifact Registry / Docker Hub, Cloud Run / GKE, Cloud SQL, Secret Manager)

---

## 3. Mature Java 21 & Spring Boot Coding Standards (Enforced Across All 100+ Services)

Every Slave Agent (`S2`, `S3`, `S4`, `S5`) MUST adhere strictly to these coding standards; Master 1 & Master 2 reject code violating any rule:

1. **Constructor Injection Only**: Use Lombok `@RequiredArgsConstructor` with `private final` fields — **NEVER** use `@Autowired` field injection.
2. **Clean Layered Boundaries**:
   - `controller/` handles HTTP routing, `@Valid` DTO validation, and `ResponseEntity` status mapping **only** — zero business logic, zero direct `Repository` injection, zero JPA `@Entity` leaks in API responses.
   - `service/impl/` enforces business rules and `@Transactional` boundaries — **NEVER** annotate pure in-memory/cache read methods with `@Transactional(readOnly = true)` (prevents unnecessary HikariCP/DB pool contention).
   - `client/` houses ALL external REST/Feign/`RestClient`/`WebClient` integrations using `ObservationRegistry`-instrumented builders from `config/` with explicit timeouts and Resilience4j circuit breakers/retries.
3. **Immutability & Financial Precision**:
   - Prefer Java 21 `record` or Lombok `@Value @Builder` for all `dto/` types.
   - Always use `BigDecimal` with explicit `RoundingMode.HALF_UP` for monetary, quantity, tax, or decimal math — **NEVER** `double` or `float`.
4. **Defensive Nullability & Domain Exceptions**:
   - Repositories return `Optional<T>`; services unwrap with `.orElseThrow(() -> new ResourceNotFoundException(...))`.
   - All custom exceptions live in `com.amsidh.mvc.<service>.exception` and extend `BaseBusinessException`. **NEVER** swallow exceptions in empty `catch` blocks or throw bare `RuntimeException` for expected business errors.
5. **Parameterized PII-Safe Logging**:
   - Always use `@Slf4j` with parameterized SLF4J placeholders (`log.info("Processed orderId={} status={}", orderId, status)`).
   - **NEVER** use `System.out.println`, `e.printStackTrace()`, or string concatenation in logs; mask sensitive fields via `PiiMaskingUtil` before logging.
6. **Concurrency & Context Integrity**:
   - Every `@Async`, `CompletableFuture.supplyAsync(..., executor)`, or multi-threaded task MUST use `tracedAsyncExecutor` or `tracedExecutorService` (`ContextPropagatingTaskDecorator` / `ContextExecutorService`) — **NEVER** bare `ForkJoinPool.commonPool()` or untraced `new Thread(...)`.
7. **Small Single-Purpose Methods & Automated Tests**:
   - Keep methods focused (`<= 35` lines target) with shallow nesting and early returns; no wildcard imports; no dead/commented-out code.
   - Achieve `>= 80%` unit + integration test coverage (`S5`) including mandatory verification tests for `TraceabilityMdcFilter`, async/CompletableFuture OTel trace propagation, PII masking, and 8-key `CommonErrorResponse`.
