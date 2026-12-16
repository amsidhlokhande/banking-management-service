# 🏛️ Account & KYC Management Service (`account-service`)

<div align="center">

### Standalone Core Banking Account, KYC, Transaction & Dormancy Microservice (`:8081`)

![Java](https://img.shields.io/badge/Java-21%20LTS-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen.svg)
![OpenAPI Scalar](https://img.shields.io/badge/API%20Docs-Scalar%20OpenAPI-6366f1.svg)
![Tracing](https://img.shields.io/badge/Traceability-Micrometer%20%2B%20OTel-blue.svg)
![Container](https://img.shields.io/badge/Build-Google%20Jib-0ea5e9.svg)
![Docs](https://img.shields.io/badge/Interactive%20Portal-Animated%20Diagrams-orange.svg)

</div>

> 🎬 **Executive Visual Presentation & Live Global Search**: Open **[`docs/ARCHITECTURE_PORTAL.html`](docs/ARCHITECTURE_PORTAL.html)** in any browser for **top-bar global search (`Ctrl+K`)**, **stakeholder component role cards**, and **animated 2D Block, Sequence & Data Flow diagrams**!
> 📖 **Full Technical Manual**: **[`docs/SERVICE_GUIDE.md`](docs/SERVICE_GUIDE.md)** | 🔌 **API Catalog**: **[`docs/API_CATALOG.md`](docs/API_CATALOG.md)** | 📜 **Project Charter**: **[`docs/PROJECT_CHARTER.md`](docs/PROJECT_CHARTER.md)** | 🔎 **Scalar API UI**: `http://localhost:8081/scalar`

---

## 📑 Table of Contents

1. [✨ Executive Summary & Business Impact](#-executive-summary--business-impact)
2. [🏗️ System Architecture & Visual Flows](#%EF%B8%8F-system-architecture--visual-flows)
3. [📦 Standardized Project Structure (`com.amsidh.mvc.account`)](#-standardized-project-structure-comamsidhmvcaccount)
4. [🔌 API Reference (Scalar UI) & Error Contract](#-api-reference-scalar-ui--error-contract)
5. [🚀 Multi-Environment Setup Guides](#-multi-environment-setup-guides)
   - [5.1 Local Windows Setup (PowerShell & Maven)](#51-local-windows-setup-powershell--maven)
   - [5.2 Docker Compose Setup (with Jib Build & Toggle)](#52-docker-compose-setup-with-jib-build--toggle)
   - [5.3 Kubernetes Setup (`k8s/` + Probes + HPA)](#53-kubernetes-setup-k8s--probes--hpa)
   - [5.4 Google Cloud (GCloud) Setup (Cloud Run / GKE)](#54-google-cloud-gcloud-setup-cloud-run--gke)
6. [🔭 End-to-End Traceability & PII Logging](#-end-to-end-traceability--pii-logging)
7. [⚡ Performance & SLA Benchmarks](#-performance--sla-benchmarks)

---

## ✨ Executive Summary & Business Impact

`account-service` is a 100% standalone microservice with zero code dependencies on `loan-service` or `card-service`, communicating exclusively over REST and decoupled JSON Kafka topics.

| Capability Pillar | What It Delivers | Business & SLA Value |
| :--- | :--- | :--- |
| **Savings & Current Sub-Services** | Policy strategy via `AccountTypePolicySubService` (`SAVINGS`: min ₹1,000, 0 overdraft, 180d dormancy; `CURRENT`: ₹0 min, ₹50,000 overdraft, 90d dormancy) | Extensible product governance without conditional sprawl |
| **End-to-End Traceability (`Micrometer + OTel`)** | `TraceabilityMdcFilter`, `ContextPropagatingTaskDecorator` (`tracedAsyncExecutor`), `ContextExecutorService` (`tracedExecutorService`), and instrumented Kafka | Zero lost `traceId` / `correlationId` across sync, async, and Kafka hops |
| **PII-Safe JSON Logging** | Structured JSON logs (`uat/prod/docker/k8s/gcloud`) with `logback-spring.xml` + `PiiMaskingUtil` | Masks email, phone, PAN, Aadhaar, and account numbers |
| **8-Key Generic Error Envelope** | Uniform `CommonErrorResponse` (`timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`) | Predictable consumer error handling across services |
| **Interactive Scalar & HTML Docs** | Live Scalar `/scalar` API UI + `docs/ARCHITECTURE_PORTAL.html` | Instant onboarding for product, QA, and partner teams |

---

## 🏗️ System Architecture & Visual Flows

```mermaid
flowchart LR
    Client(["Gateway / Loan / Card Service"]) -->|"HTTP + X-Correlation-Id + traceparent"| Filter["TraceabilityMdcFilter"]
    Filter --> Ctrl["AccountController (/api/v1/accounts)"]
    Ctrl --> Svc["AccountServiceImpl + Savings/Current Sub-Services"]
    Svc --> DB[("MySQL account_db")]
    Svc -->|"JSON String Events"| KafkaOut{{"account.events.v1"}}
    KafkaIn1{{"loan.events.v1"}} -->|"LoanAndCardEventConsumer"| Svc
    KafkaIn2{{"card.events.v1"}} -->|"LoanAndCardEventConsumer"| Svc
```

---

## 📦 Standardized Project Structure (`com.amsidh.mvc.account`)

All source packages follow `com.amsidh.mvc.account`:
- `config/`: `AsyncAndTracingConfig`, `KafkaConfig`, `OpenApiScalarConfig`, `JpaAuditingConfig`
- `controller/`: `AccountController` (`/api/v1/accounts`)
- `dto/`: Immutable Java 21 `record` & `@Value @Builder` DTOs (`ApiResponse`, `PageResponse`, `AccountSummaryResponse`, `AccountValidationResponse`, etc.)
- `entity/`: `BaseAuditEntity`, `BankAccount`, `CustomerKyc`, `AccountTransaction`, and domain enums
- `exception/`: `CommonErrorResponse`, `BaseBusinessException`, `ResourceNotFoundException`, `BusinessValidationException`, `DuplicateRequestException`, `GlobalExceptionHandler`
- `filter/`: `TraceabilityMdcFilter`
- `messaging/`: `AccountEventProducer`, `LoanAndCardEventConsumer`
- `repository/`: `BankAccountRepository`, `CustomerKycRepository`, `AccountTransactionRepository`
- `service/` & `service/impl/`: `AccountService`, `AccountServiceImpl`, `AccountTypePolicySubService`, `SavingsAccountSubService`, `CurrentAccountSubService`
- `util/`: `PiiMaskingUtil`

YAML profiles: `application.yaml`, `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml`, and `src/test/resources/application-test.yaml`.

---

## 🔌 API Reference (Scalar UI) & Error Contract

- **Interactive Scalar API Docs**: `http://localhost:8081/scalar` (OpenAPI spec at `http://localhost:8081/v3/api-docs`)
- **Actuator Health & Metrics**: `http://localhost:8081/actuator/health` & `http://localhost:8081/actuator/prometheus`
- See [`docs/API_CATALOG.md`](docs/API_CATALOG.md) for complete endpoint contracts and cURL/PowerShell samples.

---

## 🚀 Multi-Environment Setup Guides

### 5.1 Local Windows Setup (PowerShell & Maven)
```powershell
# 1. Verify JDK 21 & Maven
java -version
mvn -version

# 2. Copy environment template
Copy-Item .env.example .env

# 3. Run unit & integration tests (isolated H2 MODE=MySQL via application-test.yaml)
mvn clean test

# 4. Run locally with dev profile (skip Jib container build)
.\scripts\run-local.ps1 -Profile dev

# 5. Stop local instance
.\scripts\stop-local.ps1
```

### 5.2 Docker Compose Setup (with Jib Build & Toggle)
```powershell
# Option A: Build local container image using Jib (requires Docker Desktop)
.\scripts\build-jib.ps1 -Mode local

# Option B: Build & push image to Docker Hub using env vars (never hardcode secrets!)
$env:DOCKER_USERNAME = "<your-dockerhub-user>"
$env:DOCKER_PASSWORD = "<your-dockerhub-token>"
.\scripts\build-jib.ps1 -Mode push

# Start MySQL 8 + Apache Kafka + account-service
docker compose up -d
docker compose ps
```

### 5.3 Kubernetes Setup (`k8s/` + Probes + HPA)
```powershell
kubectl apply -f k8s/
kubectl get pods -n banking-platform
kubectl rollout status deployment/account-service -n banking-platform
```

### 5.4 Google Cloud (GCloud) Setup (Cloud Run / GKE)
```powershell
$env:GCP_PROJECT_ID = "<your-gcp-project-id>"
$env:DOCKER_USERNAME = "<your-dockerhub-user>"

# Cloud Run deployment
.\gcloud\deploy-cloudrun.ps1

# OR GKE deployment
.\gcloud\deploy-gke.ps1
```

---

## 🔭 End-to-End Traceability & PII Logging

- `TraceabilityMdcFilter` reads/generates `X-Correlation-Id` and `X-Trace-Id`, populates MDC (`correlationId`, `traceId`, `spanId`, `clientIp`, `httpMethod`, `requestUri`, `executionTimeMs`), and injects response headers before body commit.
- `CompletableFuture.supplyAsync(..., tracedAsyncExecutor)` in `AccountServiceImpl.getAccountDetails` enriches account summaries with recent transactions in parallel without losing `traceId` or `correlationId`.
- `KafkaConfig` enables Micrometer observation on both `KafkaTemplate` and `ConcurrentKafkaListenerContainerFactory`.

---

## ⚡ Performance & SLA Benchmarks

- **Target Throughput**: `100 RPS` | **P95 Latency**: `< 150 ms` | **P99 Latency**: `< 250 ms` | **Error Rate**: `< 0.1%`
- Run Grafana k6 load tests with:
```powershell
k6 run --env BASE_URL=http://localhost:8081 --env ACCOUNT_NUMBER=ACC123456789012 scripts/k6-account-service-load-test.js
```
