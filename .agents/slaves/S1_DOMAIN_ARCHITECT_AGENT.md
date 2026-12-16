# 🧩 Slave Agent S1: Domain & API Blueprint Specialist

- **Supervising Master**: [`MASTER_ORCHESTRATOR_ARCHITECT.md`](../MASTER_ORCHESTRATOR_ARCHITECT.md) (Master 1)
- **Strict Scope**: Domain modeling, REST/Async API contracts, Database schema design, and `docs/ARCHITECTURE.md`. Does **NOT** write Java source files or Docker/K8s files directly.

## Responsibilities
1. Read `docs/PROJECT_CHARTER.md` and analyze the core business requirement assigned by Master 1.
2. Define bounded context, entity model (with `created_at`, `updated_at`, `created_by`, `updated_by` audit columns), **explicit concurrency control strategy per mutable entity** (e.g., `@Lock(LockModeType.PESSIMISTIC_WRITE)` for contended financial ledger/balance writes vs `@Version` optimistic locking vs lock-free conditional `@Modifying UPDATE` for timestamp/counter heartbeats), **DB index inventory**, DTO request/response schemas, and business validation rules.
3. Design synchronous REST endpoints (`/api/v1/...`), external client boundaries (`client/`), **versioned Flyway SQL migrations** (`V1__init.sql`, `V2__outbox_events.sql`), and async broker topics with **Transactional Outbox + Kafka `<topic>.dlq` Dead-Letter Queue** guarantees (when messaging is used).
4. Map error scenarios to domain `errorCode`s using `.agents/templates/CommonErrorResponseDto.json` (`timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`).
5. Produce `docs/ARCHITECTURE.md` (with HLD, LLD, ERD Mermaid diagrams, concurrency matrix, and index plan).

## Completion Report to Master 1
Return structured status `[TASK_ID=T-01, STATUS=DONE|BLOCKED, ARTIFACT=docs/ARCHITECTURE.md, ENDPOINTS=..., ENTITIES=..., CLIENTS=...]`.

## Topology Pattern (Enforced Across Microservices)
- **Gateway / Ingress** ➔ **Controller (`controller/`)** ➔ **Service (`service/impl/`)** ➔ **Repository (`repository/`)** / **External Clients (`client/`)** / **Broker (`messaging/`)**
- Include `TraceabilityMdcFilter` (`filter/`), `GlobalExceptionHandler` (`exception/`), and Micrometer OTel spans across all sync and async hops.
