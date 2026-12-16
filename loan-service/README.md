# 🏦 Loan Origination & Servicing Microservice (`loan-service`)

<div align="center">

### Standalone Loan Origination, Disbursement, EMI Repayment & Foreclosure Engine (`PERSONAL`, `HOME`, `CAR`) on `:8082`

![Java](https://img.shields.io/badge/Java-21%20LTS-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen.svg)
![OpenAPI Scalar](https://img.shields.io/badge/API%20Docs-Scalar%20OpenAPI-6366f1.svg)
![Tracing](https://img.shields.io/badge/Traceability-Micrometer%20%2B%20OTel-blue.svg)
![Container](https://img.shields.io/badge/Build-Google%20Jib-0ea5e9.svg)
![Docs](https://img.shields.io/badge/Interactive%20Portal-Animated%20Diagrams-orange.svg)

</div>

> 🎬 **Executive Visual Presentation & Live Global Search**: Open **[`docs/ARCHITECTURE_PORTAL.html`](docs/ARCHITECTURE_PORTAL.html)** in any browser for **top-bar global search (`Ctrl+K`)**, **stakeholder component role cards**, and **animated 2D Block, Sequence & Data Flow diagrams**!
> 📖 **Full Technical Manual**: **[`docs/SERVICE_GUIDE.md`](docs/SERVICE_GUIDE.md)** | 🔌 **API Catalog**: **[`docs/API_CATALOG.md`](docs/API_CATALOG.md)** | 📜 **Project Charter**: **[`docs/PROJECT_CHARTER.md`](docs/PROJECT_CHARTER.md)** | 🔎 **Scalar API UI**: `http://localhost:8082/scalar`

---

## 📑 Table of Contents

1. [✨ Executive Summary & Business Impact](#-executive-summary--business-impact)
2. [🏗️ System Architecture & Visual Flows](#%EF%B8%8F-system-architecture--visual-flows)
3. [📦 Standardized Project Structure (`com.amsidh.mvc.loan`)](#-standardized-project-structure-comamsidhmvcloan)
4. [🔌 API Reference (Scalar UI) & Error Contract](#-api-reference-scalar-ui--error-contract)
5. [🚀 Multi-Environment Setup Guides](#-multi-environment-setup-guides)
6. [🔭 End-to-End Traceability & PII Logging](#-end-to-end-traceability--pii-logging)
7. [⚡ Performance & SLA Benchmarks](#-performance--sla-benchmarks)

---

## ✨ Executive Summary & Business Impact

| Capability Pillar | What It Delivers | Business & SLA Value |
| :--- | :--- | :--- |
| **3 Loan Product Sub-Services** | Strategy-driven rules for `PERSONAL` (11.50%), `HOME` (8.50%), and `CAR` (9.25%) loans | Exact `BigDecimal` EMI & fee math with zero code duplication |
| **Zero-Shared-Code Integration** | Sync `RestClient` account/KYC validation + async Kafka `loan.events.v1` / `account.events.v1` | 100% independent build, test, and deployment |
| **End-to-End Traceability (`Micrometer + OTel`)** | `TraceabilityMdcFilter`, `ContextPropagatingTaskDecorator`, `ContextExecutorService`, observed `RestClient` & `KafkaTemplate` | Zero `traceId` / `correlationId` loss across HTTP, `@Async`, `CompletableFuture`, and Kafka |
| **PII-Safe JSON Logging** | Structured JSON logs (`uat/prod/k8s/gcloud`) + `PiiMaskingUtil` & Logback regex masking | Compliance-ready audit streams without PII/secret exposure |
| **8-Key Uniform Error Envelope** | Standardized `CommonErrorResponse` across 400 / 404 / 422 / 503 / 500 | Predictable client error handling with `correlationId` & remediation hints |

---

## 🏗️ System Architecture & Visual Flows

```mermaid
flowchart LR
    Client(["API Gateway / Client"]) -->|"HTTPS + X-Correlation-Id + traceparent"| Filter["TraceabilityMdcFilter (:8082)"]
    Filter --> Ctrl["LoanController (/api/v1/loans)"]
    Ctrl --> Svc["LoanServiceImpl + Personal / Home / Car Sub-Services"]
    Svc -->|"Observed RestClient: GET /validation"| AccSvc["account-service (:8081)"]
    Svc --> DB[("MySQL loan_db")]
    Svc -->|"loan.events.v1 (JSON)"| Kafka{{"Apache Kafka"}}
    Kafka -->|"account.events.v1"| Consumer["AccountEventConsumer"]
    Consumer --> DB
```

---

## 📦 Standardized Project Structure (`com.amsidh.mvc.loan`)

All packages live strictly inside `com.amsidh.mvc.loan`: `client`, `config`, `controller`, `dto`, `entity`, `exception`, `filter`, `messaging`, `repository`, `service`, `service.impl`, `util`.
YAML profiles: `application.yaml`, `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml`, and `src/test/resources/application-test.yaml`.

---

## 🔌 API Reference (Scalar UI) & Error Contract

- **Interactive Scalar API Docs**: `http://localhost:8082/scalar` (OpenAPI spec at `/v3/api-docs`)
- **Actuator Health & Metrics**: `http://localhost:8082/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/prometheus`

| Method | Path | Purpose | Status |
| :--- | :--- | :--- | :---: |
| `POST` | `/api/v1/loans/apply` | Validate account via `account-service` & submit loan application | `201` |
| `POST` | `/api/v1/loans/{loanNumber}/disburse` | Disburse loan & publish `LOAN_DISBURSED` to `loan.events.v1` | `200` |
| `POST` | `/api/v1/loans/{loanNumber}/repay-emi` | Pay monthly EMI, reduce principal & publish `EMI_PAID` | `200` |
| `POST` | `/api/v1/loans/{loanNumber}/foreclose` | Foreclose active loan early & publish `LOAN_CLOSED` | `200` |
| `GET` | `/api/v1/loans/{loanNumber}` | Fetch loan summary, foreclosure estimate & repayment history (`CompletableFuture`) | `200` |
| `GET` | `/api/v1/loans/account/{accountNumber}` | List paginated loans for a customer account | `200` |

---

## 🚀 Multi-Environment Setup Guides

### 1. Local Windows Setup (PowerShell & Maven)
```powershell
# 1. Verify JDK 21 & Maven
java -version
mvn -version

# 2. Configure env vars
Copy-Item .env.example .env

# 3. Run unit & integration tests (isolated H2 + application-test.yaml)
mvn clean test

# 4. Run locally with dev profile (skip Jib container build)
.\scripts\run-local.ps1
# Or stop local process:
.\scripts\stop-local.ps1
```

### 2. Docker Compose Setup (with Jib Build & Toggle)
```powershell
# Build local container image using Jib (requires Docker Desktop)
.\scripts\build-jib.ps1 -Mode local

# Or build & push to Docker Hub using env vars (never hardcode credentials)
$env:DOCKER_USERNAME = "<your-dockerhub-user>"
$env:DOCKER_PASSWORD = "<your-dockerhub-token>"
.\scripts\build-jib.ps1 -Mode push

# Start MySQL, Kafka, and loan-service
docker compose up -d
docker compose ps
```

### 3. Kubernetes Setup (`k8s/` + Probes + HPA)
```powershell
kubectl apply -f k8s/
kubectl get pods -n banking-platform
kubectl rollout status deployment/loan-service -n banking-platform
```

### 4. Google Cloud (GCloud) Setup (Cloud Run / GKE)
```powershell
# Cloud Run deployment
.\gcloud\deploy-cloudrun.ps1 -ProjectId "<your-gcp-project>" -Region "asia-south1"

# Or GKE deployment
.\gcloud\deploy-gke.ps1 -ProjectId "<your-gcp-project>" -ClusterName "banking-gke-cluster"
```

---

## 🔭 End-to-End Traceability & PII Logging

- Inbound `X-Correlation-Id` (or `X-Request-Id`) and Micrometer `traceId`/`spanId` are captured in `TraceabilityMdcFilter` and echoed on every HTTP response (`X-Correlation-Id`, `X-Trace-Id`).
- `AsyncAndTracingConfig` propagates both OTel `TraceContext` and SLF4J `MDC` across `@Async`, `CompletableFuture.supplyAsync(..., tracedAsyncExecutor)`, `tracedExecutorService`, and `accountServiceRestClient`.
- `KafkaConfig` enables Micrometer observation on both `KafkaTemplate` and `ConcurrentKafkaListenerContainerFactory`.

---

## ⚡ Performance & SLA Benchmarks

- **Target Throughput**: `100 RPS` | **P95**: `< 150 ms` | **P99**: `< 250 ms` | **Error Rate**: `< 0.1%`
- Run load test:
```powershell
k6 run --env BASE_URL=http://localhost:8082 --env ACCOUNT_NUMBER=ACC-100001 --env TARGET_RPS=100 .\scripts\k6-loan-service-load-test.js
```
