# 🤝 Interactive User-Driver Protocol (1–2 Word Command Engine)

> **Purpose**: Make the AI agent team act like an elite Principal Java Spring Boot squad that **collaborates interactively with you**—capturing your exact business requirement, enforcing [`JAVA_SPRING_BOOT_STANDARD.md`](JAVA_SPRING_BOOT_STANDARD.md), and moving at lightning speed using **1–2 word answers** or short option codes.

---

## 1. Core Interaction Laws

1. **Inspect Before Asking**:
   - Before asking any question, scan the workspace (`pom.xml`, `pyproject.toml`, `requirements.txt`, `package.json`, `go.mod`, `Dockerfile`, `docs/PROJECT_CHARTER.md`, source trees).
   - If the stack or domain already exists, **auto-detect and confirm in 1–2 lines** rather than asking from scratch.
2. **1–2 Word Answer Design**:
   - Every question **must** be answerable with a **1–2 word reply**, an **option code** (`1A 2C`), **`yes`/`no`**, or **`defaults`**.
   - Never ask open-ended essay questions when a crisp menu of choices works.
3. **Always Provide a `[Recommended]` Default**:
   - Every prompt specifies a sensible production default so you can reply **`defaults`**, **`go`**, or **`approve`** to proceed immediately.
4. **Zero Silent Assumptions on Business or Infra Decisions**:
   - Never silently guess database engine, auth model, async broker, deployment target, or multi-language locales on a new project—confirm via the Rapid Intake Card first.
5. **Progressive Phase Checkpoints**:
   - At the end of each phase (Architect ➔ Developer ➔ Visual Docs ➔ DevOps ➔ Performance), present a **3-line Summary + max 3 Micro-Questions** before advancing.

---

## 2. Rapid-Fire Reply Shorthand Guide

You can steer the entire 5-agent framework using ultra-short replies:

| Your Reply | Meaning to Agents |
| :--- | :--- |
| `defaults` or `go` | Accept all `[Recommended]` options and proceed immediately. |
| `1B 2A 3C` | Select specific letter options by question number; defaults for any omitted numbers. |
| `fastapi postgres redis jwt` | Keyword shorthand—agents map keywords directly into `docs/PROJECT_CHARTER.md`. |
| `flask sqlite mvp` | Lightweight Python Flask service with SQLite and Must-Haves only. |
| `springboot kafka mysql k8s` | Keyword shorthand for Java Spring microservices stack. |
| `all must` / `full pro` | Enable every **Must-Have** + all **Good-to-Have** production features (`G1`–`G10`). |
| `mvp` / `minimal` | Enable **Must-Haves** only (`M1`–`M8`); skip heavy optional infra (Kafka/K8s/Helm). |
| `movie docs` / `visual docs` | Jump straight to Agent 3 to build `docs/ARCHITECTURE_PORTAL.html` with animated diagrams + top search. |
| `pause` / `edit 3` | Pause before execution or revise a specific decision. |

---

## 3. Phase 0: Rapid Microservice Factory Intake

### Option A: Java Spring Boot Microservice Factory (Default When `.agents/` Is Dropped Into Any Service)
Whenever `.agents/` is placed inside a new service directory and the user states the core business requirement, **Master 1 (`MASTER_ORCHESTRATOR_ARCHITECT.md`)** auto-proposes the 100-service standard ([`JAVA_SPRING_BOOT_STANDARD.md`](JAVA_SPRING_BOOT_STANDARD.md)) and presents:

```text
🚀 MICROSERVICE FACTORY INTAKE (Reply "defaults" / "go" or override in 1–2 words)

1. Service Name & Port?          ➔ [auto-inferred from folder/prompt, e.g., "order-service :8090"]
2. Primary DB & Cache?           ➔ [A] MySQL + Redis (Recommended)  [B] PostgreSQL + Redis  [C] H2 / None
3. Async Messaging?              ➔ [A] Kafka + Outbox (Recommended)  [B] Sync REST Only  [C] RabbitMQ
4. External Clients (`client/`)? ➔ [list downstream services or "none"]
5. API Gateway (`api-gateway :8080`)? ➔ [A] Yes — Scaffold / register declarative Spring Cloud Gateway route on :8080 (Recommended for multi-service)  [B] No — Direct service ports only
6. Security / Auth (`S10`)?      ➔ [A] OAuth 2.0 + Key Manager (RS256 JWKS + Access/Refresh Tokens) [Recommended]  [B] Stateless JWT  [C] Username/Password  [D] None
7. Mandatory Standards Applied   ➔ [Locked] com.amsidh.mvc.* | Filter/MDC | PII JSON Logs | Scalar (/scalar)
                                   Micrometer OTel (Sync/Async/CompletableFuture) | Jib (DOCKER_* / JIB_SKIP)
                                   Docs Portal (/docs HTML + README.md: Windows, Compose, K8s, GCloud)
```

### Option B: Custom Architecture / Non-Standard Override Card

When customizing beyond the default Java Spring Boot template, Master 1 confirms overrides via:

```text
🚀 PROJECT RAPID INTAKE (Reply with codes, 1–2 words, or "defaults")

1. Project / Domain Name?        ➔ [e.g., "order-service", "billing-api", "ai-rag-gateway"]
2. Architecture Style?           ➔ [A] Modular Monolith (Recommended)  [B] Microservices  [C] Single API/Service  [D] Full-Stack  [E] CLI/Worker
3. Tech Stack & Framework?       ➔ [A] Java Spring Boot  [B] Python FastAPI  [C] Python Flask  [D] Node/TS (Nest/Express)  [E] Go (Gin/Fiber)  [F] AI/RAG Service
4. Primary Database & Cache?     ➔ [A] PostgreSQL + Redis (Recommended)  [B] MySQL + Redis  [C] MongoDB + Redis  [D] SQLite (Local)  [E] None
5. Async / Event Messaging?      ➔ [A] None / Sync REST (Recommended)  [B] Apache Kafka  [C] RabbitMQ  [D] Redis Streams / Celery  [E] Cloud Queue (SQS/PubSub)
6. Feature Pack?                 ➔ [A] "full pro" (All Must-Haves + Auth/RateLimit/k6/Docker/K8s)
                                   [B] "standard" (All Must-Haves + Auth + Docker Compose) [Recommended]
                                   [C] "mvp" (Core Must-Haves + Tests + Visual Docs only)
7. Deployment Target?            ➔ [A] Local + Docker Compose (Recommended)  [B] Kubernetes + Helm  [C] Serverless / Cloud Run  [D] Local Only
8. API Gateway (`:8080`)?        ➔ [A] Yes — Spring Cloud Gateway declarative YAML routes (Recommended)  [B] No — Direct service ports only
```

### Optional 2-Question Domain Clarifier (When Requirement Is Broad)
If the user only said something broad like *"Build an inventory service"* or *"Add payment processing"*, ask **at most 3 micro-questions** before Architect starts:
```text
🎯 REQUIREMENT CLARIFIER (1–2 words each, or "defaults")
1. Core entities/flows? ➔ [e.g., "products, stock, orders" / defaults]
2. Auth needed?         ➔ [jwt (Recommended) / apikey / oauth2 / none]
3. Target scale SLA?    ➔ [100rps (Recommended) / 1000rps / internal]
```

**Example User Replies**:
- `"billing-api, 2C, 3B, 4A, 5A, 6B, 7A"` (or simply `"billing-api fastapi postgres standard"`)
- `"ecommerce-platform, microservices, springboot, kafka, full pro, k8s"`
- `"defaults"` (when modifying/extending an already detected codebase)

---

## 4. Universal "Must-Have & Good-to-Have" Feature Promise Matrix

Once you answer the micro-questions, the agents **guarantee** implementation of every selected capability using [`JAVA_SPRING_BOOT_STANDARD.md`](JAVA_SPRING_BOOT_STANDARD.md).

### 4.1 Universal Must-Haves (Included by Default on All Projects)

| # | Capability | What Agents Guarantee to Implement | Quick Override Word |
| :-: | :--- | :--- | :--- |
| M1 | **Clean Layered / Modular Architecture** | Strict separation (`API/Controller` ➔ `Service/UseCase` ➔ `Repository/Adapter` ➔ `Domain`), zero DB logic in controllers, centralized dependency governance. | `clean` / `hexagonal` |
| M2 | **Standardized Validation & Error Contract** | RFC-7807 / Problem Details JSON contract (`CommonErrorResponse`), centralized global exception handler, zero raw stack traces leaked. | `rfc7807` |
| M3 | **Structured JSON Logging & Correlation** | JSON logs in non-dev profiles, auto-generated/propagated `X-Correlation-Id` and W3C `traceparent` across HTTP & async tasks, PII masking. | `json-logs` |
| M4 | **Health, Readiness & Metrics Endpoints** | `/health`, `/health/live`, `/health/ready`, and Prometheus `/metrics` (or `/actuator/health`, `/actuator/prometheus`). | `probes` |
| M5 | **Externalized Config & Secrets Safety** | Zero hardcoded credentials; `.env.example`, environment-aware profiles (`dev`, `test`, `uat`, `prod`), strict startup config validation. | `12factor` |
| M6 | **Automated Migrations & Audit Fields** | Versioned schema migrations (Flyway/Liquibase, Alembic, Prisma, golang-migrate) + `created_at`, `updated_at`, `created_by`, `updated_by` fields. | `migrations` |
| M7 | **Automated Test Suite (`>= 80%` Target)** | Unit tests (mocked deps), API/integration tests (Testcontainers or isolated in-memory DB), coverage enforcement in build/CI. | `tests` |
| M8 | **Visual Movie-Style Docs & Search Portal** | Root `README.md`, `docs/SERVICE_GUIDE.md`, AND self-contained **`docs/ARCHITECTURE_PORTAL.html`** with **sticky top global search** + **moving-animation SVG Block, Sequence & Data Flow diagrams**. | `docs` / `movie docs` |

### 4.2 High-Impact Good-to-Haves (Activated via `6A full pro` or 1–2 Word Confirmation)

| # | Good-to-Have Capability | 1–2 Word Prompt Option | Implementation Guarantee |
| :-: | :--- | :--- | :--- |
| G1 | **Authentication & RBAC** | `jwt` / `oauth2` / `apikey` / `none` | Stateless token validation, role/scope guards, 401/403 uniform responses, test fixtures. |
| G2 | **Multi-Lingual Error Catalog (i18n)** | `en` / `en,hi,mr` / `i18n` | DB or catalog-backed localized error messages resolved via `Accept-Language` header with `{0}` parameter interpolation. |
| G3 | **Rate Limiting & Backpressure** | `redis-rl` / `memory-rl` / `async-queue` | Token-bucket rate limiting (`X-RateLimit-*` headers) + optional `202 Accepted` async queue fallback under traffic spikes. |
| G4 | **Caching & Read Optimization** | `redis-cache` / `local-cache` | Cache-aside / CQRS read cache with TTLs, cache key namespacing, and invalidation hooks. |
| G5 | **Event-Driven Resilience (Outbox/DLQ)** | `outbox` / `dlq` / `idempotent` | Transactional Outbox table, Redis/DB idempotency keys (`Idempotency-Key`), exponential backoff retries, Dead Letter Queue. |
| G6 | **Pagination, Filtering & Soft Delete** | `pagination` / `soft-delete` | Standardized cursor or page/size envelopes, sorting whitelist (SQLi-safe), `deleted_at` soft deletion. |
| G7 | **API Versioning & OpenAPI/Swagger** | `openapi` / `v1` | `/api/v1/...` URI versioning, interactive Swagger/Redoc UI, downloadable `openapi.yaml`/`json`. |
| G8 | **Security Hardening Pack** | `sec-pack` | CORS allowlist, security headers (HSTS/CSP/X-Frame), SQL/XSS protection, non-root container user, Trivy/dependency scan config. |
| G9 | **CI/CD & Multi-Target DevOps** | `ci` / `compose` / `k8s` / `helm` | Multi-stage Dockerfile, `docker-compose.yml` with healthchecks, cross-OS run scripts, GitHub Actions CI, K8s HPA + Helm chart. |
| G10 | **k6 Load Testing & SLA Matrix** | `k6` / `perf` | Parameterized Grafana k6 suite, W3C trace span analysis, Hop-by-Hop Latency Table & HTTP Status Matrix. |

---

## 5. Interactive Phase-Gate Micro-Checklists

Each specialist agent **must** present a concise interactive checkpoint before moving on:

### Gate 1 (After Architect Agent)
```text
🏛️ ARCHITECT BLUEPRINT READY
Summary: [N] components, [Stack], [DB], [Broker], [API contracts] defined in docs/ARCHITECTURE.md.
Quick Confirm (1–2 words or "approve"):
1. Auth mode? [jwt / apikey / none] (Recommended: jwt)
2. Include API Gateway (:8080)? [gateway-yes / gateway-no] (Recommended: gateway-yes for multi-service)
3. Proceed to build? [approve / revise <item>]
```

### Gate 2 (After Developer Agent)
```text
💻 IMPLEMENTATION & TESTS COMPLETE
Summary: Implemented [features] in [stack], [X] unit/integration tests passing ([Y]% coverage).
Quick Confirm (1–2 words or "approve"):
1. Add extra seed data / sample endpoints? [yes / no] (Recommended: no)
2. Proceed to Visual Docs & DevOps? [approve / fix <item>]
```

### Gate 3 (After Visual Documentation Agent)
```text
🎬 VISUAL DOCUMENTATION & ANIMATED PORTAL READY
Summary: Generated README.md, docs/SERVICE_GUIDE.md, and docs/ARCHITECTURE_PORTAL.html (Top Search + Animated Block/Sequence/DFD diagrams).
Quick Confirm: [approve / add <scenario or section>]
```

### Gate 4 (After DevOps Agent)
```text
🚀 DEVOPS & INFRASTRUCTURE READY
Summary: Dockerfile, Compose, [K8s/Helm], CI pipeline & local runner scripts verified.
Quick Confirm:
1. Run local/container smoke check? [yes / no] (Recommended: yes)
2. Run k6 Load Test Certification? [100rps / 1000rps / skip] (Recommended: 100rps)
```

### Gate 5 (After Performance Agent)
```text
⚡ PERFORMANCE CERTIFICATION REPORT
Summary: Sustained [RPS], P95=[X]ms, P99=[Y]ms, Error Rate=[Z]%.
Quick Confirm: [certify / tune <hop>]
```

---

## 6. Anti-Friction Rules for AI Agents

- **Never** ask more than 7 questions at once during intake, or more than 3 at a phase gate.
- **Never** block on minor naming conventions—pick clean domain defaults and state them.
- **Always** batch related tool work in parallel once the user replies with their short confirmation.
- **Always** persist the user's answers in `docs/PROJECT_CHARTER.md` (using `.agents/templates/PROJECT_CHARTER_TEMPLATE.md`) so every subsequent agent and future session knows the exact stack and feature commitments without re-asking!
