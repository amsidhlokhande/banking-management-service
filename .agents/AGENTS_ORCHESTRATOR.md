# 🎛️ Dual-Master Multi-Agent Factory Orchestrator Charter

> **Factory Mission**: Turn **just this `.agents/` folder + a single business requirement** into a complete, enterprise-hardened **Java 21 + Spring Boot 3.3+ microservice** — standardized for **100+ production microservices** using a strict **2-Master / 10-Slave Parallel Architecture**.

---

## 1. Dual-Master & Independent Slave Hierarchy

Every project is driven by **Two Master Orchestrator Agents** coordinating **10 Small, Specialized, Independent Slave Agents**.
- **Rule 1 (Master-Only Coordination)**: Slave agents NEVER assign work to each other or invent cross-cutting conventions; they execute their exact layered scope, update their artifact contract, and report `DONE` / `BLOCKED` back to their supervising Master Orchestrator.
- **Rule 2 (Synchronization & Parallel Waves)**: Masters analyze the business requirement, map dependencies, launch independent slaves **in parallel waves** for maximum speed, verify completion status at **Sync Barriers**, and escalate/loop defects automatically.
- **Rule 3 (Strict Blueprint Compliance)**: Every generated Java Spring Boot service MUST satisfy [`.agents/JAVA_SPRING_BOOT_STANDARD.md`](JAVA_SPRING_BOOT_STANDARD.md).

```mermaid
flowchart TD
    User(["👤 User / Product Owner<br/>(Business Requirement + 1-2 Word Prompts)"])

    User <--> M1["👑 MASTER 1: Requirement, Architecture & Domain Build Director<br/>(MASTER_ORCHESTRATOR_ARCHITECT.md)"]
    M1 <-->|"Synchronized Project Charter & Wave Handoff"| M2["👑 MASTER 2: Quality, Visual Docs, Jib/Cloud DevOps & SLA Director<br/>(MASTER_ORCHESTRATOR_RELEASE.md)"]

    subgraph Wave1["⚡ Wave 1 — Blueprint & Foundation (Parallel after S1)"]
        S1["🧩 Slave 1: Domain & API Architect<br/>(slaves/S1_DOMAIN_ARCHITECT_AGENT.md)"]
        S2["🏗️ Slave 2: Spring Core Scaffolder<br/>(slaves/S2_SPRING_CORE_SCAFFOLDER_AGENT.md)"]
        S4["🔭 Slave 4: OTel Traceability & PII Logging<br/>(slaves/S4_TRACEABILITY_LOGGING_AGENT.md)"]
    end

    subgraph Wave2["⚡ Wave 2 — Core Business, Security & Optional Edge Gateway"]
        S3["💻 Slave 3: Business Logic, JPA & Clients<br/>(slaves/S3_BUSINESS_PERSISTENCE_AGENT.md)"]
        S9["🚪 Slave 9: Declarative Spring Cloud Gateway :8080<br/>(slaves/S9_API_GATEWAY_AGENT.md, when enabled)"]
        S10["🛡️ Slave 10: Security, JWT & OAuth 2.0 Specialist<br/>(slaves/S10_SECURITY_OAUTH2_AGENT.md, when enabled)"]
    end

    subgraph Wave3["⚡ Wave 3 — Parallel Verification, Docs & Infra"]
        S5["🧪 Slave 5: Automated QA & Coverage<br/>(slaves/S5_QA_TEST_ENGINEER_AGENT.md)"]
        S6["🎬 Slave 6: Visual Boardroom Docs & 4-Env Guides<br/>(slaves/S6_VISUAL_DOCS_AGENT.md)"]
        S7["🐳 Slave 7: Jib, Compose, K8s & GCloud SRE<br/>(slaves/S7_JIB_DEVOPS_CLOUD_AGENT.md)"]
    end

    subgraph Wave4["⚡ Wave 4 — Live Traceability & Performance Certification"]
        S8["⚡ Slave 8: Grafana k6 & SLA Profiler<br/>(slaves/S8_PERFORMANCE_K6_SRE_AGENT.md)"]
    end

    M1 -->|"Assign Context"| S1
    S1 -->|"Sync Barrier 1: Contracts Ready"| M1
    M1 -->|"Parallel Dispatch"| S2
    M1 -->|"Parallel Dispatch"| S4
    S2 & S4 -->|"Sync Barrier 2: Core Plumbing + POM Ready"| M1
    M1 -->|"Assign Domain Scope"| S3
    S3 -->|"Build Gate Passed ➔ Handoff to Master 2"| M1

    M2 -->|"Parallel Dispatch"| S5
    M2 -->|"Parallel Dispatch"| S6
    M2 -->|"Parallel Dispatch"| S7
    S5 & S6 & S7 -->|"Sync Barrier 3: Tests >=80% + Docs + Jib/K8s/GCloud Ready"| M2
    M2 -->|"Assign SLA Verification"| S8
    S8 -->|"Certified SLA Report ➔ Release Signoff"| M2
    M2 -.->|"Defect Loopback (if test/SLA fails)"| M1
```

---

## 2. Master & Slave Responsibility Matrix

| Tier | File | Scope & Exact Responsibility | Supervises / Reports To |
| :--- | :--- | :--- | :--- |
| **Master 1** | [`MASTER_ORCHESTRATOR_ARCHITECT.md`](MASTER_ORCHESTRATOR_ARCHITECT.md) | Requirement analysis, Phase 0 Intake (`docs/PROJECT_CHARTER.md`), dependency graph planning, parallel dispatch & status tracking of Waves 1–2, domain consistency checks. | Coordinates with User & Master 2; directs Slaves `S1`–`S4`. |
| **Master 2** | [`MASTER_ORCHESTRATOR_RELEASE.md`](MASTER_ORCHESTRATOR_RELEASE.md) | Parallel dispatch & status tracking of Waves 3–4, QA gate enforcement, Boardroom `/docs` HTML + `README.md` audit, Jib/Compose/K8s/GCloud verification, k6 SLA signoff, defect triage back to Master 1. | Coordinates with User & Master 1; directs Slaves `S5`–`S8`. |
| **Slave 1** | [`slaves/S1_DOMAIN_ARCHITECT_AGENT.md`](slaves/S1_DOMAIN_ARCHITECT_AGENT.md) | Bounded context, entity/DTO schemas, REST endpoints, sync/async boundaries, resilience rules. | Reports to **Master 1** |
| **Slave 2** | [`slaves/S2_SPRING_CORE_SCAFFOLDER_AGENT.md`](slaves/S2_SPRING_CORE_SCAFFOLDER_AGENT.md) | `pom.xml` (Scalar OpenAPI, Actuator, DevTools, Lombok, Jib), `com.amsidh.mvc.<svc>` packages (`config/`, `exception/`, `filter/`), `application*.yaml` (5 YAML files). | Reports to **Master 1** |
| **Slave 3** | [`slaves/S3_BUSINESS_PERSISTENCE_AGENT.md`](slaves/S3_BUSINESS_PERSISTENCE_AGENT.md) | Domain `controller/`, `dto/`, `entity/`, `repository/`, `service/impl/`, `client/`, `util/`, `messaging/` using Slave 2 & Slave 4 infrastructure. | Reports to **Master 1** |
| **Slave 4** | [`slaves/S4_TRACEABILITY_LOGGING_AGENT.md`](slaves/S4_TRACEABILITY_LOGGING_AGENT.md) | `logback-spring.xml` JSON + full/partial PII masking + Micrometer OTel context propagation (`Filter`, `@Async`, `CompletableFuture`, `ExecutorService`, `RestClient`/Kafka). | Reports to **Master 1** |
| **Slave 5** | [`slaves/S5_QA_TEST_ENGINEER_AGENT.md`](slaves/S5_QA_TEST_ENGINEER_AGENT.md) | JUnit 5 + Mockito + MockMvc tests, `application-test.yaml`, PII masking & OTel propagation tests, coverage gate (`>= 80%`). | Reports to **Master 2** |
| **Slave 6** | [`slaves/S6_VISUAL_DOCS_AGENT.md`](slaves/S6_VISUAL_DOCS_AGENT.md) | `README.md`, `docs/ARCHITECTURE_PORTAL.html` (Search + Moving Block/Seq/DFD), `docs/SERVICE_GUIDE.md` with **Windows, Docker Compose, K8s & GCloud setup guides**. | Reports to **Master 2** |
| **Slave 7** | [`slaves/S7_JIB_DEVOPS_CLOUD_AGENT.md`](slaves/S7_JIB_DEVOPS_CLOUD_AGENT.md) | Jib plugin (`DOCKER_USERNAME`, `DOCKER_PASSWORD`, `JIB_SKIP`), PowerShell local scripts, `docker-compose.yml`, `k8s/`, and `gcloud/` setup & CI/CD. | Reports to **Master 2** |
| **Slave 8** | [`slaves/S8_PERFORMANCE_K6_SRE_AGENT.md`](slaves/S8_PERFORMANCE_K6_SRE_AGENT.md) | Parameterized k6 load tests (dynamic inputs + URL `name` tags), OTel hop-by-hop profiling, Hikari/cache tuning, SLA tables. | Reports to **Master 2** |
| **Slave 9** | [`slaves/S9_API_GATEWAY_AGENT.md`](slaves/S9_API_GATEWAY_AGENT.md) | Optional declarative Spring Cloud Gateway (`:8080` single entry, YAML context-path routes, L7/L4 load balancing, correlation filter, fallbacks). | Reports to **Master 1** |
| **Slave 10** | [`slaves/S10_SECURITY_OAUTH2_AGENT.md`](slaves/S10_SECURITY_OAUTH2_AGENT.md) | OAuth 2.0 Key Manager (`access`/`refresh` tokens, JWKS), Gateway JWT authentication, and service-level `@PreAuthorize` RBAC + ownership checks. | Reports to **Master 1** |

---

## 3. Master Synchronization Board (Live Status Protocol)

Both Masters maintain a synchronized **Execution Board** across every wave:

```text
| Task ID | Wave | Slave | Assigned Scope | Dependencies | Status | Verified Artifact |
| :--- | :-: | :-: | :--- | :--- | :--- | :--- |
| T-01 | W1 | S1 | Domain spec, APIs, DB schema | Phase 0 Charter | DONE | docs/ARCHITECTURE.md |
| T-02 | W1 | S2 | POM, Filter, Exception, Scalar, 5 YAMLs | T-01 | IN_PROGRESS | pom.xml, filter/, exception/ |
| T-03 | W1 | S4 | PII Logback + Sync/Async OTel propagation | T-01 | IN_PROGRESS | logback-spring.xml, config/ |
| T-04 | W2 | S3 | Domain Service, Repo, Client, Controller | T-02, T-03 | WAITING | controller/, service/, entity/ |
| T-09 | W2 | S9 | Declarative API Gateway :8080 / Route YAML (optional) | T-01 | OPTIONAL | api-gateway/ or gateway YAML routes |
| T-10 | W2 | S10 | OAuth 2.0 Key Manager + Gateway/Service Security (optional) | T-01 | OPTIONAL | key-manager-service/, SecurityConfig, RBAC tests |
| T-05 | W3 | S5 | Unit + Integration + Trace/PII Tests | T-04 (Master 1 Handoff) | WAITING | src/test/** |
| T-06 | W3 | S6 | README.md + /docs HTML Portal + 4-Env Docs | T-04 (Master 1 Handoff) | WAITING | README.md, docs/ |
| T-07 | W3 | S7 | Jib, Compose, K8s, GCloud, Windows Scripts | T-04 (Master 1 Handoff) | WAITING | k8s/, gcloud/, scripts/ |
| T-08 | W4 | S8 | k6 Load + Traceability Certification | T-05, T-07 | WAITING | scripts/k6-*.js, SLA report |
```

> **Single Source of Truth**: Every rule across all 8 slave specialists is anchored to [`JAVA_SPRING_BOOT_STANDARD.md`](JAVA_SPRING_BOOT_STANDARD.md) and verified by Master 1 and Master 2.
