# 📋 Phase 2 Execution Workflow: Polyglot Core Engineering & Testing

## 1. Objective
**Master Orchestrator 1** launches **Wave 1 (`S2` Core Scaffolder + `S4` OTel Traceability & PII Logging in parallel)**, synchronizes at Barrier 2, then dispatches **Wave 2 (`S3` Business Logic, JPA & Clients)** before handing off to **Master Orchestrator 2** for **Wave 3 (`S5` QA Engineer)**.

---

## 2. Step-by-Step Implementation Sequence

### Step 2.1: Wave 1 Parallel Foundation (`S2` + `S4`)
1. **`S2` Core Scaffolder**: Generate `pom.xml` (`pom-microservice-template.xml` with Scalar `/scalar`, Actuator, DevTools, Lombok, Jib), `com.amsidh.mvc.<service>/{client,config,controller,dto,entity,exception,filter,repository,service,util}`, `TraceabilityMdcFilter`, `GlobalExceptionHandler` + 8-key `CommonErrorResponse`, and all 5 YAML files (`application.yaml`, `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml`, `src/test/resources/application-test.yaml`).
2. **`S4` Traceability & PII Logging**: Configure `logback-spring.xml` (JSON in `uat/prod/docker/k8s/gcloud` with full & partial PII masking), `PiiMaskingUtil`, and Micrometer OTel propagation across Sync HTTP, `@Async`, `CompletableFuture`, `ExecutorService`, and Kafka/messaging.

### Step 2.2: Wave 2 Business Implementation (`S3`), Optional Gateway (`S9`) & Security (`S10`), and Wave 3 QA (`S5`)
1. **`S3` Business Developer**: Implement domain controllers, DTOs, entities, repositories, external `client/` beans, and services (never annotating pure in-memory cache reads with `@Transactional`).
2. **`S10` Security Specialist (when `G1` active)**: Wire OAuth 2.0 Key Manager (`access`/`refresh` tokens + JWKS), Gateway JWT validation, and downstream `@PreAuthorize` RBAC + customer ownership enforcement (`SPRING_SECURITY_OAUTH2_TEMPLATES.md`).
3. **`S5` QA Engineer**: Run `mvn test` using `application-test.yaml` verifying business rules, security (`401`/`403`/`200`), `TraceabilityMdcFilter`, async OTel continuity, PII masking, and 8-key error payloads (`>= 80%` coverage).

### Step 2.3: Domain Logic & Selected Good-to-Haves (`G1`–`G7`)
1. Implement strict layered flow: `Controller/Router ➔ Service/UseCase ➔ Repository/Adapter`.
2. Wire selected Good-to-Haves from `docs/PROJECT_CHARTER.md`:
   - `G1` Auth/RBAC (`jwt` / `apikey`)
   - `G2` Multi-lingual error catalog (`Accept-Language`)
   - `G3` Rate limiting / `202 Accepted` async ingress queue
   - `G4` Redis/local caching
   - `G5` Transactional Outbox + idempotent consumer + DLQ
   - `G6` Pagination, filtering & soft delete
- **`G7` OpenAPI 3 + Scalar UI (`/v3/api-docs` & `/scalar`)**

### Step 2.4: Automated Testing (`M7`) & Gate 2
1. Write unit tests (mocked repositories/clients) and API integration tests (isolated test DB / Testcontainers).
2. Run `mvn clean test` using `src/test/resources/application-test.yaml` and verify **>= 80% coverage**.
3. Present **Gate 2** summary with actual test counts and ask user confirmation (`approve` / `yes` / `fix <item>`).
