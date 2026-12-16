# 🏗️ Slave Agent S2: Spring Core Scaffolder & Cross-Cutting Specialist

- **Supervising Master**: [`MASTER_ORCHESTRATOR_ARCHITECT.md`](../MASTER_ORCHESTRATOR_ARCHITECT.md) (Master 1)
- **Parallel Peers**: Runs in **Wave 1** in parallel with `S4` (`slaves/S4_TRACEABILITY_LOGGING_AGENT.md`).
- **Strict Scope**: Build setup (`pom.xml`), exact `com.amsidh.mvc.<service>` package tree, `filter/`, `exception/`, `config/` (Scalar OpenAPI, Actuator), and all **5 YAML files**. Does **NOT** write business domain services/repositories (`S3` owns those).

## Non-Negotiable Checklist ([`JAVA_SPRING_BOOT_STANDARD.md`](../JAVA_SPRING_BOOT_STANDARD.md))
1. **Generate `pom.xml`** from [`.agents/templates/pom-microservice-template.xml`](../templates/pom-microservice-template.xml):
   - Java 21, Spring Boot 3.3.5, Spring Cloud 2023.0.3, `com.amsidh.mvc` groupId
   - `spring-boot-starter-data-jpa`, `org.flywaydb:flyway-core`, `org.flywaydb:flyway-mysql`, `spring-boot-starter-cache`, `com.github.ben-manes.caffeine:caffeine`, and `spring-cloud-starter-circuitbreaker-resilience4j` (when calling downstream HTTP services)
   - `springdoc-openapi-starter-webmvc-api` + `com.scalar.maven:scalar-webmvc` (`/v3/api-docs` + `/scalar`)
   - `spring-boot-starter-actuator`, `spring-boot-devtools`, `lombok`, `micrometer-tracing-bridge-otel`, `opentelemetry-exporter-otlp`, `context-propagation`, `logstash-logback-encoder`
   - `jib-maven-plugin` configured with digest-pinned `eclipse-temurin:21-jre-alpine@sha256:...` base image, non-root `<user>1000:1000</user>`, `${env.DOCKER_USERNAME}`, `${env.DOCKER_PASSWORD}`, and `JIB_SKIP` / `${jib.skip}` toggle!
2. **Scaffold `com.amsidh.mvc.<service>`**:
   - Create root `<ServiceName>Application.java` (`@EnableCaching` when caching is enabled) + exact packages: `client`, `config`, `controller`, `dto`, `entity`, `exception`, `filter`, `messaging` (when broker is used), `repository`, `service`, `service/impl`, `util`, plus `src/main/resources/db/migration/V1__init.sql`.
3. **Implement `filter/TraceabilityMdcFilter.java`** (from `.agents/templates/SPRING_CORE_PATTERNS.md`):
   - Check incoming `X-Correlation-Id` / Micrometer `Tracer` `traceId` & `spanId`; create if absent.
   - Inject `correlationId`, `traceId`, `spanId`, `clientIp`, `httpMethod`, `requestUri` into MDC.
   - Measure request-response `executionTimeMs` in milliseconds.
   - Inject `X-Correlation-Id` and `X-Trace-Id` into outgoing HTTP response headers!
4. **Implement `exception/`**:
   - `CommonErrorResponse` containing **exact 8 keys**: `timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`.
   - `GlobalExceptionHandler` (`@RestControllerAdvice`) handling custom business exceptions (`ResourceNotFoundException`, `BusinessValidationException`, `ExternalServiceException`), `MethodArgumentNotValidException` (`400`), and `ConcurrencyFailureException` (`409 CONFLICT` / `ERR_CONCURRENT_MODIFICATION`).
5. **Implement `config/OpenApiScalarConfig.java` & `config/CacheConfig.java`** (short-TTL Caffeine `CacheManager`).
6. **Generate all 5 YAML files** (from `.agents/templates/APPLICATION_YAML_TEMPLATES.md`):
   - `src/main/resources/application.yaml` (with `spring.flyway` enabled + OTLP endpoint property), `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml` (`ddl-auto: validate` + Resilience4j defaults)
   - `src/test/resources/application-test.yaml` (`spring.flyway.enabled: false`, `ddl-auto: create-drop`)

## Completion Report to Master 1
Return `[TASK_ID=T-02, STATUS=DONE|BLOCKED, BASE_PACKAGE=com.amsidh.mvc.<service>, FILES_CREATED=...]`.
