# 📘 Step-by-Step Guide: How to Build Any Microservice Using `.agents/`

> **Goal**: Copy this `.agents/` folder into **any** new microservice directory, describe your **business requirement**, and let **Master 1 + Master 2** orchestrate all **10 specialist slave agents** (including optional `S9` Declarative Spring Cloud Gateway and `S10` OAuth 2.0 / JWT Security) to build, test, document, containerize (Jib), deploy, and load-test your Java 21 Spring Boot microservice end-to-end.

---

## Step 1: Copy `.agents/` Into Your New Microservice Folder

Create an empty folder for your microservice and copy the entire `.agents/` directory into it:

```powershell
mkdir order-management-service
Copy-Item -Recurse -Path path\to\.agents -Destination order-management-service\.agents
cd order-management-service
```

You do **not** need to edit any file inside `.agents/`. Everything inside `.agents/` is reusable across **100+ microservices**.

---

## Step 2: Open the Workspace & Send Your Business Requirement

Open the new folder in Antigravity and paste a short prompt describing **what business problem this microservice solves** (entities, APIs, external services it calls, events, and port).

### Copy-Paste Prompt Template
```text
Follow .agents/AGENTS_ORCHESTRATOR.md to build <service-name> on port <port>.

Business Requirement:
- Core entities & domain rules: <describe entities, fields, calculations, state transitions>
- APIs needed: <list endpoints e.g., create, get by id, update status, search>
- External service calls (if any): <downstream APIs / clients>
- Async events (if any): <Kafka topics to publish or consume>
```

### Example Prompt
```text
Follow .agents/AGENTS_ORCHESTRATOR.md to build order-management-service on port 8090.

Business Requirement:
- Manage customer orders (orderId, customerId, sku, quantity, unitPrice, totalAmount, status).
- Validate stock via inventory-service client before confirming an order.
- Persist orders in MySQL with Transactional Outbox and publish OrderConfirmed events to Kafka.
- Expose REST endpoints to create an order, fetch order by orderId, and list customer orders.
```

---

## Step 3: Confirm the 60-Second Rapid Intake (`1–2 Words`)

**Master 1 (`MASTER_ORCHESTRATOR_ARCHITECT.md`)** reads `.agents/JAVA_SPRING_BOOT_STANDARD.md` and asks at most **one quick confirmation card** (service name/port, DB/cache, Kafka/sync, external clients, **and whether you want an API Gateway on `:8080`**).

Reply with **1–2 words**:
- **`defaults`** or **`go`** — Accept all recommended production defaults.
- Or override specific items (e.g., **`mysql kafka inventory-service`** or **`postgres sync-only`**).

Master 1 locks your choices into `docs/PROJECT_CHARTER.md`.

---

## Step 4: Watch the Dual-Master Parallel Pipeline Execute

Once confirmed, **Master 1** and **Master 2** execute four synchronized waves automatically:

```text
[Master 1: Architecture & Build]
  ├── Slave S1 ➔ Designs bounded context, entities, APIs, DB schema (docs/ARCHITECTURE.md)
  ├── Wave 1 Parallel:
  │     ├── Slave S2 ➔ Generates pom.xml (Scalar, Actuator, DevTools, Lombok, Jib),
  │     │              com.amsidh.mvc.<svc> packages, TraceabilityMdcFilter,
  │     │              GlobalExceptionHandler (8 JSON keys), and all 5 YAML files
  │     └── Slave S4 ➔ Configures logback-spring.xml (JSON + Full/Partial PII Masking),
  │                    PiiMaskingUtil, and Micrometer + OTel across Sync, @Async,
  │                    CompletableFuture, ExecutorService & Kafka
  └── Wave 2:
        ├── Slave S3  ➔ Implements your controller, dto, entity, repository, client,
        │               service/impl & util business logic
        ├── Slave S9  ➔ (When enabled) Creates or updates declarative Spring Cloud Gateway (:8080/:443) YAML routes
        └── Slave S10 ➔ (When enabled) Implements OAuth 2.0 Key Manager, Gateway JWT auth, and service RBAC/ownership

[Master 2: QA, Visual Docs, DevOps & Performance]
  ├── Wave 3 Parallel:
  │     ├── Slave S5 ➔ Runs JUnit 5 + Mockito + MockMvc tests (application-test.yaml),
  │     │              verifies OTel async propagation, PII masking & 8-key errors (>=80%)
  │     ├── Slave S6 ➔ Builds README.md, docs/ARCHITECTURE_PORTAL.html (Search + Movie
  │     │              Animations), docs/SERVICE_GUIDE.md & 4-Environment Setup Guides
  │     └── Slave S7 ➔ Creates Windows scripts, docker-compose.yml, k8s/, gcloud/ & Jib config
  └── Wave 4:
        └── Slave S8 ➔ Creates Grafana k6 load test script with dynamic inputs & trace headers
```

> If **Master 2** finds any test failure, trace gap, or bottleneck during Waves 3–4, it routes a structured defect back to **Master 1** for targeted repair before final signoff.

---

## Step 5: Approve Phase Gates With Short Replies

At checkpoints, simply reply using short commands:

| Command | What Happens Next |
| :--- | :--- |
| **`approve`** / **`go`** | Approves the current gate and moves immediately to the next wave. |
| **`fix <detail>`** | Fixes a specific endpoint, schema, validation rule, or diagram before proceeding. |
| **`add <scenario>`** | Adds an extra animated flow scenario inside `docs/ARCHITECTURE_PORTAL.html`. |
| **`100rps`** / **`1000rps`** / **`skip`** | Selects target Grafana k6 load test RPS (or skips live k6 execution). |

---

## Step 6: Run & Inspect Your Finished Microservice

Every completed microservice delivers identical standards out of the box:

### 6.1 Run Locally on Windows (Dev Mode, Jib Skipped)
```powershell
$env:JIB_SKIP = "true"
mvn clean test
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```
- **Interactive Scalar API UI**: `http://localhost:<port>/scalar`
- **OpenAPI Spec**: `http://localhost:<port>/v3/api-docs`
- **Actuator Health & Metrics**: `http://localhost:<port>/actuator/health`
- **Interactive Animated Docs Portal**: Open `docs/ARCHITECTURE_PORTAL.html` in Chrome/Edge (`Ctrl+K` global search + animated topology, sequence movie player & data flow).

### 6.2 Build & Push OCI Image With Google Jib
```powershell
# Build image locally into Docker Desktop
$env:JIB_SKIP = "false"
mvn clean package -Pdocker-local

# Push image to Docker Hub using env credentials
$env:DOCKER_USERNAME = "<your-dockerhub-user>"
$env:DOCKER_PASSWORD = "<your-dockerhub-token>"
mvn clean package -Pdocker-push
```

### 6.3 Deploy to Docker Compose, Kubernetes, or Google Cloud
Follow the generated setup sections in your new service's `README.md` or `docs/SERVICE_GUIDE.md`:
- **Docker Compose**: `docker compose up -d`
- **Kubernetes**: `kubectl apply -f k8s/`
- **Google Cloud**: `.\gcloud\deploy-cloudrun.ps1`

---

## Quick Checklist: What Never Changes Across All 100+ Services
Every microservice generated by `.agents/` guarantees:
1. Root package `com.amsidh.mvc.<service>` (`client`, `config`, `controller`, `dto`, `entity`, `exception`, `filter`, `repository`, `service`, `util`)
2. All 5 YAML files (`application.yaml`, `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml`, `src/test/resources/application-test.yaml`)
3. `TraceabilityMdcFilter` (`X-Correlation-Id`, `traceId`, `executionTimeMs`, outgoing response headers)
4. Generic `CommonErrorResponse` (`timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`)
5. Structured JSON logging + Full/Partial PII masking in `logback-spring.xml`
6. Micrometer + OpenTelemetry continuity across Sync HTTP, `@Async`, `CompletableFuture`, threads, and messaging
7. OpenAPI Scalar UI, Actuator, DevTools, Lombok, and Jib (`DOCKER_USERNAME`, `DOCKER_PASSWORD`, `JIB_SKIP`)
8. `README.md` + `/docs/ARCHITECTURE_PORTAL.html` with Windows, Docker Compose, Kubernetes, and GCloud setup guides
