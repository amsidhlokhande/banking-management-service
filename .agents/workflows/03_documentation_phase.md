# 📋 Phase 3 Execution Workflow: Visual Movie-Style Docs & Search Portal

## 1. Objective
**Master Orchestrator 2** directs **Slave S6 (`slaves/S6_VISUAL_DOCS_AGENT.md`)** in parallel during Wave 3 to produce Boardroom-grade, searchable, animated documentation covering **Local Windows**, **Docker Compose**, **Kubernetes**, and **Google Cloud** setups.

---

## 2. Step-by-Step Documentation Sequence

### Step 3.1: Inspect Real Codebase Artifacts (Zero Guessing)
Scan and extract verified facts from the actual workspace:
1. Services, entrypoints, ports, config files, and `.env.example`.
2. Controllers / Routers / Consumers, exact URI paths, HTTP methods, request/response DTOs/schemas, validation rules.
3. Services, Repositories, Entities/Models, Migrations/DDL, Cache keys, and Broker topics.
4. Error codes, localized messages, scripts, Dockerfiles, and K8s manifests.

### Step 3.2: Build the Interactive Animated Visual Portal (`docs/ARCHITECTURE_PORTAL.html`)
Using [`.agents/templates/INTERACTIVE_SERVICE_PORTAL_TEMPLATE.html`](../templates/INTERACTIVE_SERVICE_PORTAL_TEMPLATE.html), populate a self-contained `docs/ARCHITECTURE_PORTAL.html` containing:
1. **Sticky Top Global Search Bar (`Ctrl+K` / `/`)**:
   - Indexes every section, capability, service role, business flow, API, event stream, data ledger, error code, and SLA target.
   - Selecting a result jumps directly to the section and flashes a highlight ring.
2. **Animated Block / System Topology Diagram (SVG)**:
   - Continuous glowing data packets moving along protocol paths (`HTTP`, `Cache`, `DB`, `Broker`).
   - Traffic flow filter (`All`, `Read Path`, `Write + Outbox`, `Async Event`) + stakeholder-ready node inspector explaining **what role each component plays, its business responsibilities, connections, and SLA value** (never exposing internal class names or file paths).
3. **Animated Sequence Diagram ("Movie Player")**:
   - Play / Pause / Prev / Next / Speed (`0.5x`–`2.5x`, default slow glide) + Continuous Loop + Scenario switcher + Click-on-logo inline payload inspection.
   - Unbroken 2D request-response motion (forward = Request/Event, halt = Processing at leg, backward = Response, vertical = lifeline descent) + synchronized **Live Step Narrator** explaining the business action, capability stage, and clean payload.
4. **Animated Data Flow Diagram (DFD)**:
   - Live animated particle pipeline showing payload transformation stage-by-stage from raw request to persisted state, emitted event, and JSON envelope response.
5. **Step-by-Step Interactive Reference**:
   - Copyable `curl` & PowerShell snippets, DB schema cards, error matrix, env vars, run commands, and performance SLA metrics.

### Step 3.3: Generate Markdown Guides (`README.md` & `docs/SERVICE_GUIDE.md`)
1. Populate `README.md` (with prominent links to `docs/ARCHITECTURE_PORTAL.html`, `docs/SERVICE_GUIDE.md`, `/scalar`, and all 4 setup guides: **Local Windows**, **Docker Compose**, **Kubernetes**, **GCloud**) using [`.agents/templates/README_TEMPLATE.md`](../templates/README_TEMPLATE.md).
2. Populate `docs/SERVICE_GUIDE.md` (and `docs/API_CATALOG.md` for multi-service repos) with Mermaid HLD/LLD/ERD diagrams (quoting complex node labels), copyable payloads, error matrices, and 4-environment operational playbooks.

### Step 3.4: Interactive Gate 3
Present **Gate 3** summary and ask if the user wants to add any extra animated scenario or proceed to DevOps.
