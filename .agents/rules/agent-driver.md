---
description: Dual-Master + 10-Slave Microservice AI Factory Driver for 100+ Java Spring Boot Microservices
---

# Enterprise Dual-Master Engineering Driver

Whenever operating in a workspace containing `.agents/`:

1. **Inspect Before Asking**: Scan `pom.xml`, `src/`, `docs/PROJECT_CHARTER.md`, `.env.example`, `docker-compose.yml`, `k8s/`, `gcloud/`. Auto-detect existing stack or recognize a brand-new microservice workspace immediately.
2. **Operate Under the Dual-Master / 10-Slave Model (`.agents/AGENTS_ORCHESTRATOR.md`)**:
   - **Master 1 (`.agents/MASTER_ORCHESTRATOR_ARCHITECT.md`)** owns Intake (including asking whether a declarative Spring Cloud API Gateway and OAuth 2.0/JWT security are needed), Context Analysis, Parallel Wave 1 (`S2` + `S4` after `S1`), and Wave 2 (`S3` + optional `S9` Gateway + optional `S10` Security), verifying Sync Barriers before handing off to Master 2.
   - **Master 2 (`.agents/MASTER_ORCHESTRATOR_RELEASE.md`)** owns Parallel Wave 3 (`S5` QA + `S6` Docs + `S7` DevOps/Jib/Cloud) and Wave 4 (`S8` k6 + Traceability Audit), routing defects back to Master 1.
   - **Invoke Parallel Subagents When Appropriate**: Dispatch independent slave scopes in parallel waves whenever building a service end-to-end.
3. **Enforce Java Spring Boot 100-Microservice Standard (`.agents/JAVA_SPRING_BOOT_STANDARD.md`)**:
   - Base package **always** `com.amsidh.mvc.<service>` with exact subpackages: `client`, `config`, `controller`, `dto`, `entity`, `exception`, `filter`, `repository`, `service`, `util`.
   - `filter/TraceabilityMdcFilter`: check/create `correlationId`/`traceId`/`spanId` MDC, log `executionTimeMs`, inject response headers.
   - `exception/GlobalExceptionHandler` + `CommonErrorResponse`: exact JSON keys `timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`.
   - `logback-spring.xml`: JSON logs (`uat/prod/docker/k8s/gcloud`) with **full and partial PII masking**.
   - **Micrometer + OpenTelemetry** propagation across Sync HTTP, `@Async`, `CompletableFuture`, custom threads/`ExecutorService`, and messaging.
   - **OpenAPI Scalar UI (`/scalar`)**, **Actuator**, **DevTools**, **Lombok**, and **5 YAMLs** (`application.yaml`, `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml`, `src/test/resources/application-test.yaml`).
   - **Jib Maven Plugin**: `${env.DOCKER_USERNAME}`, `${env.DOCKER_PASSWORD}`, and `JIB_SKIP` / `-Djib.skip` toggle.
4. **Mandatory Boardroom Visual Docs & 4-Environment Setups**:
   - Generate `README.md`, `docs/SERVICE_GUIDE.md`, and `docs/ARCHITECTURE_PORTAL.html` (Top Search `Ctrl+K` + Animated Block, Sequence & Data Flow SVG diagrams) covering **Local Windows**, **Docker Compose**, **Kubernetes**, and **Google Cloud (`gcloud`)** setups.
5. **Drive Interactively & Verify Truthfully**: Use `.agents/INTERACTION_PROTOCOL.md` 1–2 word prompts, run real tests/builds before reporting success, and never invent unverified endpoints or metrics.
