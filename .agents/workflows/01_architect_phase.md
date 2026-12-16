# 📋 Phase 1 Execution Workflow: Universal Architecture & Blueprint

## 1. Objective
**Master Orchestrator 1** directs **Slave S1 (`slaves/S1_DOMAIN_ARCHITECT_AGENT.md`)** to convert `docs/PROJECT_CHARTER.md` into `docs/ARCHITECTURE.md` enforcing [`JAVA_SPRING_BOOT_STANDARD.md`](../JAVA_SPRING_BOOT_STANDARD.md) (`com.amsidh.mvc.<service>`, Scalar OpenAPI, Jib, OTel traceability, and `CommonErrorResponse` 8-key error contract).

---

## 2. Step-by-Step Execution Sequence

### Step 1.1: Pre-Flight Charter & Stack Check
1. Read `docs/PROJECT_CHARTER.md` (if missing, run **Phase 0 Rapid Intake** in `INTERACTION_PROTOCOL.md`).
2. Enforce [`JAVA_SPRING_BOOT_STANDARD.md`](../JAVA_SPRING_BOOT_STANDARD.md) (`com.amsidh.mvc.<service>`, Scalar OpenAPI, Jib, OTel traceability, PII JSON logging, and 8-key `CommonErrorResponse`).

### Step 1.2: Bounded Contexts & Sync/Async Boundaries
1. Define system modules or microservices, ports, and responsibilities.
2. Specify synchronous API boundaries (`/api/v1/...`), asynchronous queues/topics (if messaging is enabled in Charter), and **declarative API Gateway (`:8080`) context-path prefix** if unified edge routing is enabled.
3. Design edge backpressure: rate limiting + optional `202 Accepted` async ingress queue when `G3` is active.

### Step 1.3: Dependency & Security Governance
1. Specify the stack's single-source dependency governance:
   - Java: Parent POM/BOM (`zero child versions`)
   - Python: `pyproject.toml` + `uv.lock`
   - Node: `pnpm-workspace.yaml` + `pnpm-lock.yaml`
   - Go: `go.mod` + `go.sum`
2. Define Auth/RBAC (`jwt` / `oauth2` / `apikey` / `none`), CORS, and secret management (12-factor `.env.example`).

### Step 1.4: Data Model, Error Contract & Contracts
1. Design entities, audit columns (`created_at`, `updated_at`, `created_by`, `updated_by`), indexes, and Outbox table (if `G5` active).
2. Standardize RFC-7807 error contract (`.agents/templates/CommonErrorResponseDto.json`).
3. Write `docs/ARCHITECTURE.md` with HLD, LLD, and ERD Mermaid diagrams.

### Step 1.5: Interactive Gate 1
Present a 3-line summary + max 3 micro-questions (`Auth mode?`, `API Gateway on :8080?`, `Proceed?`) and await user confirmation (`approve` / `defaults` / 1–2 word overrides).
