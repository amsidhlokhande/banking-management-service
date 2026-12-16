# 📜 Project Charter Template (`docs/PROJECT_CHARTER.md`)

> **Instructions for Agents**: Whenever **Phase 0 (Rapid Intake)** finishes for a new project or major feature, persist the confirmed decisions into `docs/PROJECT_CHARTER.md` using this template. Every downstream agent (`Architect`, `Developer`, `Documentation`, `DevOps`, `Performance`) MUST read `docs/PROJECT_CHARTER.md` first so the user is never asked the same question twice.

---

# 🧭 Project Charter: `{PROJECT_NAME}`

- **Status**: `ACTIVE` | `IN_DESIGN` | `IN_BUILD` | `CERTIFIED`
- **Last Updated**: `{YYYY-MM-DD}`
- **Interactive Mode**: `1-2 Word Rapid Driver`

---

## 1. Core Decisions (Captured in Phase 0 Intake)

| Decision | Selected Choice | Notes / Overrides |
| :--- | :--- | :--- |
| **Project / Domain Name** | `{PROJECT_NAME}` | `{SHORT_DESCRIPTION}` |
| **Architecture Style** | `{Modular Monolith / Microservices / Single API / Full-Stack / CLI-Worker}` | `{DETAILS}` |
| **Tech Stack & Standard** | `Java 21 + Spring Boot 3.3+ (com.amsidh.mvc.<svc>)` | See `.agents/JAVA_SPRING_BOOT_STANDARD.md` |
| **Primary DB & Cache** | `{PostgreSQL + Redis / MySQL + Redis / MongoDB + Redis / SQLite / None}` | `{DETAILS}` |
| **Async / Event Messaging** | `{None / Apache Kafka / RabbitMQ / Redis Streams-Celery / Cloud Queue}` | `{TOPICS_OR_QUEUES}` |
| **Feature Pack Level** | `{full pro / standard / mvp}` | `{DETAILS}` |
| **Deployment Target** | `{Local + Docker Compose / Kubernetes + Helm / Cloud Run / Local Only}` | `{DETAILS}` |
| **API Gateway (`:8080`)** | `{Yes — Spring Cloud Gateway (/context/**) / No — Direct Ports}` | `{ROUTE_IDS_AND_CONTEXT_PATH}` |

---

## 2. Domain Scope (Confirmed via Requirement Clarifier)

### 2.1 Core Entities / Resources
- `{Entity 1}`: `{Key fields & relationships}`
- `{Entity 2}`: `{Key fields & relationships}`

### 2.2 Core API Endpoints & Events
| Type | Method / Topic | Path / Channel | Purpose | Sync / Async |
| :--- | :--- | :--- | :--- | :--- |
| `REST` | `GET` | `/api/v1/{resource}` | `{Description}` | `Sync` |
| `REST` | `POST` | `/api/v1/{resource}` | `{Description}` | `{Sync / 202 Async}` |
| `EVENT` | `PUB/SUB` | `{topic.name}` | `{Description}` | `Async` |

---

## 3. Active Feature Commitments

### 3.1 Universal Must-Haves (Always Active)
- [x] `M1` Clean Layered / Modular Architecture
- [x] `M2` Standardized Validation & RFC-7807 Error Contract
- [x] `M3` Structured JSON Logging, `X-Correlation-Id` & W3C `traceparent`
- [x] `M4` Health, Readiness & Prometheus Metrics Endpoints
- [x] `M5` Externalized 12-Factor Config & `.env.example` (Zero Hardcoded Secrets)
- [x] `M6` Versioned Schema Migrations & Audit Fields
- [x] `M7` Automated Test Suite (`>= 80%` Coverage Target)
- [x] `M8` Publication-Grade Docs + **Interactive Animated Visual Portal (`docs/ARCHITECTURE_PORTAL.html`)**

### 3.2 Selected Good-to-Haves
- [ ] `G1` Authentication & RBAC: `{jwt / oauth2 / apikey / none}`
- [ ] `G2` Multi-Lingual Error Catalog (i18n): `{en / en,hi,mr / custom}`
- [ ] `G3` Rate Limiting & Async Backpressure: `{redis-rl / memory-rl / async-queue / none}`
- [ ] `G4` Distributed Caching & Read Optimization: `{redis-cache / local-cache / none}`
- [ ] `G5` Event-Driven Resilience (Outbox / Idempotency / DLQ): `{enabled / skipped}`
- [ ] `G6` Pagination, Filtering & Soft Delete: `{enabled / skipped}`
- [ ] `G7` OpenAPI 3 + Scalar UI (`/v3/api-docs` & `/scalar`): `{enabled / skipped}`
- [ ] `G8` Security Hardening & Full/Partial PII Log Masking: `{enabled / skipped}`
- [ ] `G9` Google Jib (`DOCKER_USERNAME`/`PASSWORD`/`JIB_SKIP`) & 4-Env Ops (`Windows / Compose / K8s / GCloud`): `{targets}`
- [ ] `G10` k6 Load Testing & Hop-by-Hop SLA Matrix: `{Target RPS, P99 ms}`

---

## 4. Non-Functional & Performance SLAs

| Metric | Target SLA | Measured Result |
| :--- | :--- | :--- |
| **Target Throughput** | `{e.g., 100 RPS / 1,000+ RPS}` | `{Pending}` |
| **P95 Latency** | `{e.g., < 80 ms}` | `{Pending}` |
| **P99 Latency** | `{e.g., < 120 ms}` | `{Pending}` |
| **Failure / Drop Rate** | `< 0.01% (Zero 529s)` | `{Pending}` |
| **Test Coverage** | `>= 80%` | `{Pending}` |

---

## 5. Interactive Phase Gate Log

| Gate | Phase | Status | User Confirmation | Date |
| :---: | :--- | :--- | :--- | :--- |
| **Gate 0** | Rapid Intake & Charter | `PENDING` | `{User reply}` | `{Date}` |
| **Gate 1** | Architect Blueprint | `PENDING` | `{User reply}` | `{Date}` |
| **Gate 2** | Implementation & Tests | `PENDING` | `{User reply}` | `{Date}` |
| **Gate 3** | Visual Docs & Animated Portal | `PENDING` | `{User reply}` | `{Date}` |
| **Gate 4** | DevOps & Infra | `PENDING` | `{User reply}` | `{Date}` |
| **Gate 5** | k6 Performance Certification | `PENDING` | `{User reply}` | `{Date}` |
