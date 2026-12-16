# 🤖 Antigravity Enterprise Microservice AI Factory (100+ Microservices Ready)

Welcome to the **Dual-Master / 10-Slave Multi-Agent Engineering Factory** — designed so you can **copy this `.agents/` folder into any new microservice folder**, give only your **core business requirement**, and have an elite autonomous engineering squad architect, scaffold, build, test, visually document, containerize (Jib), deploy (Windows, Docker Compose, Kubernetes, Google Cloud), optionally expose via a declarative **Spring Cloud API Gateway (`:8080`)**, secure via **OAuth 2.0 / JWT (`S10`)**, and load-test the entire microservice end-to-end.

> 📘 **New Here? Follow the Step-by-Step Playbook**: **[`HOW_TO_USE.md`](HOW_TO_USE.md)** *(Includes copy-paste prompts, 1–2 word intake commands, Jib/env toggles, and verification checklist)*

---

## 🌟 Built for 100+ Uniform Java Spring Boot Microservices

Every Java Spring Boot microservice built with `.agents/` strictly follows [`JAVA_SPRING_BOOT_STANDARD.md`](JAVA_SPRING_BOOT_STANDARD.md):

1. **Dual-Master Orchestration & Parallel Slave Execution (`AGENTS_ORCHESTRATOR.md`)**:
   - **Master 1 (`MASTER_ORCHESTRATOR_ARCHITECT.md`)**: Analyzes business requirements, decomposes tasks, runs **Wave 1 (`S2` + `S4`) in parallel** after `S1`, then executes `S3` business logic, and sync-checks before handoff.
   - **Master 2 (`MASTER_ORCHESTRATOR_RELEASE.md`)**: Runs **Wave 3 (`S5` QA + `S6` Visual Docs + `S7` Jib/Cloud DevOps) in parallel**, then Wave 4 (`S8` k6 + Traceability Audit), routing defects cleanly back to Master 1.
   - **All 8 Slaves (`slaves/S1`–`S8`)** operate independently on clean layered scopes and report only to their supervising Master Orchestrator.
2. **Identical `com.amsidh.mvc` Package & 5-Profile Config Standard**:
   - Root package `com.amsidh.mvc.<service>` with exact subpackages: `client`, `config`, `controller`, `dto`, `entity`, `exception`, `filter`, `repository`, `service`, `util`.
   - Standard YAMLs: `application.yaml`, `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml`, `src/test/resources/application-test.yaml`.
3. **All Mandatory Cross-Cutting Enterprise Concerns Built In**:
   - **`TraceabilityMdcFilter` (`filter/`)**: Checks/generates `X-Correlation-Id` + `traceId`/`spanId` MDC, measures `executionTimeMs`, and adds traceability headers to outgoing HTTP responses.
   - **Micrometer + OpenTelemetry End-to-End Traceability**: Continuous context propagation across **Sync HTTP (`RestClient`/`WebClient`/Feign)**, **`@Async`**, **`CompletableFuture`**, **Multithreading / Concurrent Requests**, and **Messaging (Kafka)**.
   - **JSON Logging + Full/Partial PII Masking (`logback-spring.xml` + `PiiMaskingUtil`)**: Single-line JSON in `uat/prod/docker/k8s/gcloud`, with full masking of passwords/tokens/secrets and partial masking of emails/phones/cards.
   - **Generic Error Response (`exception/GlobalExceptionHandler`)**: Uniform JSON with exact 8 required keys: `timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`.
   - **Developer Experience**: **OpenAPI 3 + Scalar UI (`/scalar`)**, **Spring Boot Actuator**, **DevTools**, and **Lombok**.
4. **Google Jib Plugin with Env Auth & Toggle (`pom.xml`)**:
   - Uses `${env.DOCKER_USERNAME}` & `${env.DOCKER_PASSWORD}` for Docker Hub push, and supports `JIB_SKIP=true` / `-Djib.skip=true` to toggle Jib on/off cleanly.
5. **Boardroom Visual Docs (`README.md` + `/docs/ARCHITECTURE_PORTAL.html`)**:
   - Top-searchable (`Ctrl+K`) visual portal with moving-animation **Block**, **Sequence**, and **Data Flow** diagrams + complete **Local Windows**, **Docker Compose**, **Kubernetes**, and **Google Cloud (`gcloud`)** setup guides.

---

## 👑 Master & Slave Roster

| Tier | Agent File | Responsibility | Reports To |
| :--- | :--- | :--- | :--- |
| **Master 1** | [`MASTER_ORCHESTRATOR_ARCHITECT.md`](MASTER_ORCHESTRATOR_ARCHITECT.md) | Requirement intake, dependency decomposition, Waves 1–2 parallel dispatch, build gate. | User & Master 2 |
| **Master 2** | [`MASTER_ORCHESTRATOR_RELEASE.md`](MASTER_ORCHESTRATOR_RELEASE.md) | Waves 3–4 parallel dispatch, QA/Docs/Jib/GCloud/k6 certification, defect routing. | User & Master 1 |
| **Slave 1** | [`slaves/S1_DOMAIN_ARCHITECT_AGENT.md`](slaves/S1_DOMAIN_ARCHITECT_AGENT.md) | Bounded context, entity/DTO design, API & async contracts (`docs/ARCHITECTURE.md`). | Master 1 |
| **Slave 2** | [`slaves/S2_SPRING_CORE_SCAFFOLDER_AGENT.md`](slaves/S2_SPRING_CORE_SCAFFOLDER_AGENT.md) | `pom.xml` (Scalar, Actuator, DevTools, Lombok, Jib), `com.amsidh.mvc.<svc>`, `filter/`, `exception/`, `config/`, 5 YAMLs. | Master 1 |
| **Slave 3** | [`slaves/S3_BUSINESS_PERSISTENCE_AGENT.md`](slaves/S3_BUSINESS_PERSISTENCE_AGENT.md) | Business `controller/`, `dto/`, `entity/`, `repository/`, `service/impl/`, `client/`, `util/`. | Master 1 |
| **Slave 4** | [`slaves/S4_TRACEABILITY_LOGGING_AGENT.md`](slaves/S4_TRACEABILITY_LOGGING_AGENT.md) | `logback-spring.xml` JSON + PII masking + Micrometer OTel across sync/`@Async`/`CompletableFuture`/threads/messaging. | Master 1 |
| **Slave 5** | [`slaves/S5_QA_TEST_ENGINEER_AGENT.md`](slaves/S5_QA_TEST_ENGINEER_AGENT.md) | JUnit 5 + Mockito + MockMvc tests, `application-test.yaml`, trace & PII tests (`>=80%`). | Master 2 |
| **Slave 6** | [`slaves/S6_VISUAL_DOCS_AGENT.md`](slaves/S6_VISUAL_DOCS_AGENT.md) | `README.md` + `/docs/ARCHITECTURE_PORTAL.html` + `SERVICE_GUIDE.md` with **Windows, Compose, K8s & GCloud setups**. | Master 2 |
| **Slave 7** | [`slaves/S7_JIB_DEVOPS_CLOUD_AGENT.md`](slaves/S7_JIB_DEVOPS_CLOUD_AGENT.md) | Jib (`DOCKER_USERNAME`/`PASSWORD`/`JIB_SKIP`), Windows `.ps1`, Compose, `k8s/`, `gcloud/`, CI/CD. | Master 2 |
| **Slave 8** | [`slaves/S8_PERFORMANCE_K6_SRE_AGENT.md`](slaves/S8_PERFORMANCE_K6_SRE_AGENT.md) | Dynamic k6 load tests (`name` tags, W3C `traceparent`), bottleneck RCA & SLA report. | Master 2 |
| **Slave 9** | [`slaves/S9_API_GATEWAY_AGENT.md`](slaves/S9_API_GATEWAY_AGENT.md) | Optional declarative Spring Cloud Gateway (`:8080` single entry, YAML routes, context paths, load balancing). | Master 1 |
| **Slave 10** | [`slaves/S10_SECURITY_OAUTH2_AGENT.md`](slaves/S10_SECURITY_OAUTH2_AGENT.md) | OAuth 2.0 Key Manager, JWT Gateway auth, service-level RBAC (`@PreAuthorize`) & ownership checks. | Master 1 |

---

## 🚀 How to Use Across 100+ Microservices (2-Step Launch)

1. **Copy `.agents/`** into a brand-new microservice directory (e.g., `order-management-service/.agents/`).
2. **Send your core business requirement** (e.g., *"Build `order-management-service` on port 8090 to manage customer orders, stock validation client call, MySQL persistence, and Kafka order events."*).
3. **Master 1 & Master 2 automatically run Phase 0 ➔ Wave 1 ➔ Wave 2 ➔ Wave 3 ➔ Wave 4**, using crisp **1–2 word confirmations** (`INTERACTION_PROTOCOL.md`).
