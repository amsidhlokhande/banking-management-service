# 🏛️ {PROJECT_DISPLAY_NAME}

<div align="center">

### {PROJECT_TAGLINE}

![Java](https://img.shields.io/badge/Java-21%20LTS-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen.svg)
![OpenAPI Scalar](https://img.shields.io/badge/API%20Docs-Scalar%20OpenAPI-6366f1.svg)
![Tracing](https://img.shields.io/badge/Traceability-Micrometer%20%2B%20OTel-blue.svg)
![Container](https://img.shields.io/badge/Build-Google%20Jib-0ea5e9.svg)
![Docs](https://img.shields.io/badge/Interactive%20Portal-Animated%20Diagrams-orange.svg)

</div>

> 🎬 **Executive Visual Presentation & Live Global Search**: Open **[`docs/ARCHITECTURE_PORTAL.html`](docs/ARCHITECTURE_PORTAL.html)** in any browser for **top-bar global search (`Ctrl+K`)**, **stakeholder component role cards**, and **animated 2D Block, Sequence & Data Flow diagrams**!
> 📖 **Full Technical Manual**: **[`docs/SERVICE_GUIDE.md`](docs/SERVICE_GUIDE.md)** | 📜 **Project Charter**: **[`docs/PROJECT_CHARTER.md`](docs/PROJECT_CHARTER.md)** | 🔎 **Scalar API UI**: `http://localhost:{PORT}/scalar`

---

## 📑 Table of Contents

1. [✨ Executive Summary & Business Impact](#-executive-summary--business-impact)
2. [🏗️ System Architecture & Visual Flows](#%EF%B8%8F-system-architecture--visual-flows)
3. [📦 Standardized Project Structure (`com.amsidh.mvc`)](#-standardized-project-structure-comamsidhmvc)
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

> **Boardroom Standard**: Focus on **what** the microservice delivers for customers, reliability, compliance, traceability, and scale.

| Capability Pillar | What It Delivers | Business & SLA Value |
| :--- | :--- | :--- |
| **Clean Layered Architecture (`com.amsidh.mvc`)** | Strict controller ➔ service ➔ repository ➔ client isolation | Consistent structure across 100+ enterprise microservices |
| **End-to-End Traceability (`Micrometer + OTel`)** | Trace & correlation propagation across HTTP, `@Async`, `CompletableFuture`, threads, and events | Instant root-cause visibility across every hop |
| **PII-Safe JSON Logging** | Structured JSON logs (`uat/prod/k8s`) with full & partial PII masking | Compliance-ready audit streams without credential/PII exposure |
| **Generic Error Envelope** | Uniform error JSON (`timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`) | Predictable consumer handling and zero leaked internals |
| **Interactive Scalar & HTML Docs** | Live Scalar `/scalar` API UI + `/docs/ARCHITECTURE_PORTAL.html` | Self-service onboarding in minutes |

---

## 🏗️ System Architecture & Visual Flows

```mermaid
flowchart LR
    Client(["Consumers / Gateway"]) -->|"HTTPS + X-Correlation-Id + traceparent"| App["{SERVICE_NAME} (:8080)"]
    App -->|"Read / Write"| DB[("Database")]
    App -.->|"Async Events"| Broker{{"Kafka / Broker"}}
```

---

## 📦 Standardized Project Structure (`com.amsidh.mvc`)

All packages follow `com.amsidh.mvc.{SERVICE_SUBPACKAGE}`: `client`, `config`, `controller`, `dto`, `entity`, `exception`, `filter`, `repository`, `service`, `util`.
YAML profiles: `application.yaml`, `application-dev.yaml`, `application-uat.yaml`, `application-prod.yaml`, and `src/test/resources/application-test.yaml`.

---

## 🔌 API Reference (Scalar UI) & Error Contract

- **Interactive Scalar API Docs**: `http://localhost:{PORT}/scalar` (OpenAPI spec at `/v3/api-docs`)
- **Actuator Health & Metrics**: `http://localhost:{PORT}/actuator/health` & `/actuator/prometheus`

---

## 🚀 Multi-Environment Setup Guides

### 5.1 Local Windows Setup (PowerShell & Maven)
```powershell
# 1. Verify JDK 21 & Maven
java -version
mvn -version

# 2. Configure env vars & start backing infra if needed
Copy-Item .env.example .env

# 3. Run unit & integration tests (uses application-test.yaml)
mvn clean test

# 4. Run locally with dev profile (skip Jib container build)
$env:JIB_SKIP = "true"
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### 5.2 Docker Compose Setup (with Jib Build & Toggle)
```powershell
# Option A: Build local container image using Jib (requires Docker Desktop)
$env:JIB_SKIP = "false"
mvn clean package -Pdocker-local

# Option B: Build & push image to Docker Hub using env vars (never hardcode secrets!)
$env:DOCKER_USERNAME = "<your-dockerhub-user>"
$env:DOCKER_PASSWORD = "<your-dockerhub-token>"
mvn clean package -Pdocker-push

# Start full Docker Compose stack
docker compose up -d
docker compose ps
```

### 5.3 Kubernetes Setup (`k8s/` + Probes + HPA)
```powershell
# 1. Apply Namespace, ConfigMap, Secrets, Deployment, Service & HPA
kubectl apply -f k8s/

# 2. Watch rollout & check pods
kubectl get pods -n {K8S_NAMESPACE}
kubectl rollout status deployment/{SERVICE_NAME} -n {K8S_NAMESPACE}
```

### 5.4 Google Cloud (GCloud) Setup (Cloud Run / GKE)
```powershell
# 1. Authenticate & set active project/region
gcloud auth login
gcloud config set project {GCP_PROJECT_ID}
gcloud config set run/region {GCP_REGION}

# 2. Deploy container image to Cloud Run (or apply k8s/ to GKE cluster)
gcloud run deploy {SERVICE_NAME} `
  --image docker.io/{DOCKER_USER}/{SERVICE_NAME}:latest `
  --platform managed `
  --port {PORT} `
  --set-env-vars SPRING_PROFILES_ACTIVE=prod `
  --allow-unauthenticated
```

---

## ⚡ Performance & SLA Benchmarks
See [`.agents/guides/LOAD_TESTING_GUIDE.md`](.agents/guides/LOAD_TESTING_GUIDE.md) and [`docs/ARCHITECTURE_PORTAL.html`](docs/ARCHITECTURE_PORTAL.html) for Grafana k6 commands and audited SLA tables.
