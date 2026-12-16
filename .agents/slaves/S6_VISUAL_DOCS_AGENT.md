# 🎬 Slave Agent S6: Visual Boardroom Docs & 4-Environment Guide Architect

- **Supervising Master**: [`MASTER_ORCHESTRATOR_RELEASE.md`](../MASTER_ORCHESTRATOR_RELEASE.md) (Master 2)
- **Parallel Peers**: Runs in **Wave 3** in parallel with `S5` and `S7`.
- **Strict Scope**: `README.md`, `docs/ARCHITECTURE_PORTAL.html`, `docs/SERVICE_GUIDE.md`, and `docs/API_CATALOG.md`.

## Mandatory Documentation Standards
1. **Verify Real Codebase Only**: Inspect actual controllers, DTOs, YAML profiles, `TraceabilityMdcFilter`, `logback-spring.xml`, `pom.xml` Jib config, Docker Compose, `k8s/`, and `gcloud/` scripts—never invent endpoints or behavior.
2. **Boardroom "What, Not How" Clarity**: Architecture summaries, Block Diagram inspector cards, and Executive sections explain business capabilities, roles, reliability, traceability, and SLAs without dumping internal class names.
3. **Interactive Visual Portal (`docs/ARCHITECTURE_PORTAL.html`)**:
   - Built from [`.agents/templates/INTERACTIVE_SERVICE_PORTAL_TEMPLATE.html`](../templates/INTERACTIVE_SERVICE_PORTAL_TEMPLATE.html).
   - **Sticky Top Search (`Ctrl+K`)** indexing sections, endpoints, flows, errors, schemas, and setup commands.
   - **Animated Block Topology Diagram**, **Animated 2D Sequence Movie Player** (continuous loop, slow default glide, forward=REQ / halt=processing / backward=RES, per-leg colors, click-on-logo inline payload popover), and **Animated Data Flow Diagram (DFD)**.
   - Includes Scalar API link (`/scalar`), OpenAPI `/v3/api-docs`, Actuator probes, PII-safe JSON logs, and Micrometer OTel traceability flows.
4. **Mandatory 4-Environment Setup Guides** (Present in `README.md`, `docs/SERVICE_GUIDE.md`, AND `docs/ARCHITECTURE_PORTAL.html`):
   - **Setup 1: Local Windows Setup** (JDK 21, Maven, `.env`, `$env:JIB_SKIP="true"`, `mvn spring-boot:run -Dspring-boot.run.profiles=dev`, `/scalar`)
   - **Setup 2: Docker Compose Setup** (`JIB_SKIP=false`, `DOCKER_USERNAME` / `DOCKER_PASSWORD`, `mvn clean package -Pdocker-local` / `-Pdocker-push`, `docker compose up -d`)
   - **Setup 3: Kubernetes Setup** (`kubectl apply -f k8s/`, readiness/liveness probes, HPA)
   - **Setup 4: Google Cloud (GCloud) Setup** (`gcloud auth`, `gcloud config`, Artifact Registry / Docker Hub, `gcloud run deploy` or GKE deployment, Cloud SQL & Secret Manager env wiring)

## Completion Report to Master 2
Return `[TASK_ID=T-06, STATUS=DONE|BLOCKED, PORTAL_JS_CHECK=PASS, ENV_SETUPS_INCLUDED=WINDOWS+COMPOSE+K8S+GCLOUD]`.

## 5 Mandatory Portal Pillars (`docs/ARCHITECTURE_PORTAL.html`)
1. **Sticky Top Search (`Ctrl+K` / `/`)**: Live filtering with smooth scroll + flash highlight.
2. **Animated Block Topology Diagram (SVG)**: Continuous glowing data packets + Traffic Mode Filter + Boardroom Role Inspector ("What, Not How" — zero internal class names).
3. **Animated 2D Sequence Movie Player**: Play/Pause/Prev/Next/Loop/Speed (`0.5x`–`2.5x`, default slow glide), forward=REQ/EVT, halt=Processing, backward=RES, vertical=lifeline descent, per-leg badge colors, click-on-logo inline payload popover.
4. **Animated Data Flow Diagram (DFD)**: Live stage-by-stage transformation particles + clickable input/output payload inspection.
5. **Interactive Reference**: API Explorer (with Scalar `/scalar` link), Schemas, Error Matrix (`8` standard JSON keys), Traceability/PII rules, 4-Env Setup Commands, and SLA Benchmarks.
