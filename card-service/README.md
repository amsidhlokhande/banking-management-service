# 💳 Card Issuance & Lifecycle Microservice (`card-service`)

<div align="center">

### Standalone Debit & Credit Card Issuance, PIN Activation, Freeze/Block Governance, Limits & Real-Time Spend Authorization

![Java](https://img.shields.io/badge/Java-21%20LTS-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen.svg)
![OpenAPI Scalar](https://img.shields.io/badge/API%20Docs-Scalar%20OpenAPI-6366f1.svg)
![Tracing](https://img.shields.io/badge/Traceability-Micrometer%20%2B%20OTel-blue.svg)
![Container](https://img.shields.io/badge/Build-Google%20Jib-0ea5e9.svg)
![Docs](https://img.shields.io/badge/Interactive%20Portal-Animated%20Diagrams-orange.svg)

</div>

> 🎬 **Executive Visual Presentation & Live Global Search**: Open **[`docs/ARCHITECTURE_PORTAL.html`](docs/ARCHITECTURE_PORTAL.html)** in any browser for **top-bar global search (`Ctrl+K`)**, **stakeholder component role cards**, and **animated 2D Block, Sequence & Data Flow diagrams**!
> 📖 **Full Technical Manual**: **[`docs/SERVICE_GUIDE.md`](docs/SERVICE_GUIDE.md)** | 🔌 **API Catalog**: **[`docs/API_CATALOG.md`](docs/API_CATALOG.md)** | 📜 **Project Charter**: **[`docs/PROJECT_CHARTER.md`](docs/PROJECT_CHARTER.md)** | 🔎 **Scalar API UI**: `http://localhost:8083/scalar`

---

## 📑 Table of Contents

1. [✨ Executive Summary & Business Impact](#-executive-summary--business-impact)
2. [🏗️ System Architecture & Visual Flows](#%EF%B8%8F-system-architecture--visual-flows)
3. [📦 Standardized Project Structure (`com.amsidh.mvc.card`)](#-standardized-project-structure-comamsidhmvccard)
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

| Capability Pillar | What It Delivers | Business & SLA Value |
| :--- | :--- | :--- |
| **Dual Card Product Sub-Services** | Dedicated `DebitCardSubService` (account-balance backed) & `CreditCardSubService` (revolving credit line) | Clean product policy isolation with zero shared code across services |
| **Zero-Raw-PAN & SHA-256 PIN Security** | Never stores or logs raw 16-digit PAN or 4-digit PIN; masks responses & hashes with SHA-256 | PCI-friendly data posture and leak-proof logs (`PiiMaskingUtil` + Logback) |
| **End-to-End Traceability (`Micrometer + OTel`)** | Propagates `X-Correlation-Id`, `traceId`, and `spanId` across MVC, `RestClient`, `CompletableFuture`, virtual threads, and Kafka | Instant root-cause correlation across `card-service` and `account-service` |
| **Event-Driven Account Sync (`Kafka`)** | Publishes `card.events.v1` (`CARD_ISSUED`, `CARD_STATUS_CHANGED`, `CARD_TXN_AUTHORIZED`) and auto-freezes active `DEBIT` cards on `account.events.v1` dormancy/freeze | Real-time fraud & dormancy protection without tight coupling |
| **Uniform 8-Key Error Envelope** | Standardized `CommonErrorResponse` (`timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`) | Predictable consumer error handling and zero leaked stack traces |

---

## 🏗️ System Architecture & Visual Flows

```mermaid
flowchart LR
    Client(["Mobile / POS / API Gateway"]) -->|"HTTPS + X-Correlation-Id + traceparent"| Filter["TraceabilityMdcFilter"]
    Filter --> Ctrl["CardController (/api/v1/cards, :8083)"]
    Ctrl --> Svc["CardServiceImpl + Debit/Credit Sub-Services"]
    Svc -->|"Observed RestClient: GET /validation"| AccSvc["account-service (:8081)"]
    Svc -->|"Read / Write"| DB[("MySQL card_db")]
    Svc -->|"Publish JSON"| KafkaOut{{"card.events.v1"}}
    KafkaIn{{"account.events.v1"}} -->|"AccountEventConsumer"| Svc
```

---

## 📦 Standardized Project Structure (`com.amsidh.mvc.card`)

All packages strictly follow `com.amsidh.mvc.card`: `client`, `config`, `controller`, `dto`, `entity`, `exception`, `filter`, `messaging`, `repository`, `service`, `service.impl`, `util`.
YAML profiles: `application.yaml`, `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml`, and `src/test/resources/application-test.yaml`.

---

## 🔌 API Reference (Scalar UI) & Error Contract

- **Interactive Scalar API Docs**: `http://localhost:8083/scalar` (OpenAPI spec at `/v3/api-docs`)
- **Actuator Health & Metrics**: `http://localhost:8083/actuator/health` & `/actuator/prometheus`
- **Full Payload & cURL Catalog**: [`docs/API_CATALOG.md`](docs/API_CATALOG.md)

---

## 🚀 Multi-Environment Setup Guides

### 5.1 Local Windows Setup (PowerShell & Maven)
```powershell
# 1. Verify JDK 21 & Maven
java -version
mvn -version

# 2. Configure env vars
Copy-Item .env.example .env

# 3. Run unit & integration tests (isolated H2 MODE=MySQL)
mvn clean test

# 4. Run locally on port 8083 with dev profile (skip Jib container build)
.\scripts\run-local.ps1

# 5. Stop local instance on port 8083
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

# Start MySQL 8 + Apache Kafka + card-service (:8083)
docker compose up -d
docker compose ps
```

### 5.3 Kubernetes Setup (`k8s/` + Probes + HPA)
```powershell
kubectl apply -f k8s/
kubectl get pods -n banking-core
kubectl rollout status deployment/card-service -n banking-core
```

### 5.4 Google Cloud (GCloud) Setup (Cloud Run / GKE)
```powershell
# Deploy to Cloud Run
$env:GCP_PROJECT_ID = "<your-gcp-project>"
$env:DOCKER_USERNAME = "<your-dockerhub-user>"
$env:ACCOUNT_SERVICE_URL = "https://<account-service-url>"
.\gcloud\deploy-cloudrun.ps1

# Or deploy to GKE
.\gcloud\deploy-gke.ps1 -ProjectId "<your-gcp-project>"
```

---

## 🔭 End-to-End Traceability & PII Logging

- `TraceabilityMdcFilter` reads/generates `X-Correlation-Id` and Micrometer `traceId`/`spanId`, logs `executionTimeMs`, and echoes `X-Correlation-Id` and `X-Trace-Id` response headers.
- `AsyncAndTracingConfig` propagates OTel `TraceContext` and `MDC` across `@Async`, `CompletableFuture.supplyAsync(..., tracedAsyncExecutor)`, virtual-thread `tracedExecutorService`, and `observedRestClient`.
- `KafkaConfig` enables `observationEnabled = true` on `KafkaTemplate` and `ConcurrentKafkaListenerContainerFactory`.
- `logback-spring.xml` switches between colored console (`dev`/`test`) and single-line JSON (`uat`/`prod`/`k8s`/`gcloud`) while masking secrets, PINs, emails, phones, and card/account numbers.

---

## ⚡ Performance & SLA Benchmarks

- **Target Throughput**: `100 RPS` | **P95**: `< 150 ms` | **P99**: `< 250 ms` | **Error Rate**: `< 0.1%`
- Run load test:
```powershell
k6 run --env BASE_URL=http://localhost:8083 --env CARD_ID=1 --env ACCOUNT_NUMBER=ACC100001 scripts/k6-card-service-load-test.js
```
