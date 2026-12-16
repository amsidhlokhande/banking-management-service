# 🧭 Project Charter: `card-service`

- **Status**: `ACTIVE`
- **Last Updated**: `2026-12-15`
- **Interactive Mode**: `1-2 Word Rapid Driver` (`default` confirmed)

---

## 1. Core Decisions (Captured in Phase 0 Intake)

| Decision | Selected Choice | Notes / Overrides |
| :--- | :--- | :--- |
| **Project / Domain Name** | `card-service` | Card Issuance & Lifecycle (`DEBIT`, `CREDIT` sub-services) on `:8083` |
| **Architecture Style** | `Independent Microservice Repo` | Zero shared code; REST (`AccountServiceClient`) + Kafka communication only |
| **Tech Stack & Standard** | `Java 21 + Spring Boot 3.3.5 (com.amsidh.mvc.card)` | Compliant with `.agents/JAVA_SPRING_BOOT_STANDARD.md` |
| **Primary DB & Cache** | `MySQL 8 (card_db)` + `H2 (test)` | Isolated MySQL schema per service; no Redis to keep simple |
| **Async / Event Messaging** | `Apache Kafka (JSON)` | Publishes `card.events.v1`; consumes `account.events.v1` |
| **Feature Pack Level** | `standard + banking-core` | Must-Haves M1–M8 + Scalar, OTel, PII Masking, Jib, 4-Env Ops, k6 |
| **Deployment Target** | `Windows + Docker Compose + Kubernetes + GCloud` | Full 4-environment setup + Jib containerization |

---

## 2. Domain Scope

### 2.1 Core Entities / Resources
- `BankCard`: `id`, `cardNumberMasked`, `cardLast4`, `cardHash`, `accountNumber`, `customerId`, `cardType` (`DEBIT`, `CREDIT`), `cardNetwork` (`VISA`, `MASTERCARD`, `RUPAY`), `status` (`INACTIVE`, `ACTIVE`, `FROZEN`, `BLOCKED`, `EXPIRED`), `pinHash`, `expiryMonth`, `expiryYear`, `dailyLimit`, `creditLimit`, `availableCredit`, `dailySpentAmount`, `lastSpendDate`, `pinSet`, plus `BaseAuditEntity`.
- `CardTransaction`: `id`, `txnRef` (unique), `cardId`, `accountNumber`, `cardType`, `merchantName`, `amount`, `status` (`AUTHORIZED`, `DECLINED`), `declineReason`, `authorizedAt`.

### 2.2 Core API Endpoints & Events
| Type | Method / Topic | Path / Channel | Purpose | Sync / Async |
| :--- | :--- | :--- | :--- | :--- |
| `REST` | `POST` | `/api/v1/cards/issue` | Issue Debit or Credit card after validating account & KYC via `account-service` | `Sync` |
| `REST` | `POST` | `/api/v1/cards/{cardId}/activate` | Activate card and set 4-digit PIN (hashed, PII-masked) | `Sync` |
| `REST` | `PATCH` | `/api/v1/cards/{cardId}/status` | Freeze, Unblock, or Block card (`ACTIVE`, `FROZEN`, `BLOCKED`) | `Sync` |
| `REST` | `POST` | `/api/v1/cards/{cardId}/authorize` | Authorize Debit/Credit card transaction against limits & status | `Sync` |
| `REST` | `PATCH` | `/api/v1/cards/{cardId}/limits` | Update daily spend / credit limit within sub-service caps | `Sync` |
| `REST` | `GET` | `/api/v1/cards/{cardId}` | Get masked card summary + recent transactions (async enriched) | `Sync` |
| `REST` | `GET` | `/api/v1/cards/account/{accountNumber}` | List all cards linked to an account | `Sync` |
| `EVENT` | `PUB` | `card.events.v1` | `CARD_ISSUED`, `CARD_STATUS_CHANGED`, `CARD_TXN_AUTHORIZED` | `Async` |
| `EVENT` | `SUB` | `account.events.v1` | Auto-freezes linked `DEBIT` cards if account becomes `DORMANT`/`FROZEN`/`CLOSED` | `Async` |

---

## 3. Active Feature Commitments

### 3.1 Universal Must-Haves (Always Active)
- [x] `M1` Clean Layered Architecture (`com.amsidh.mvc.card`)
- [x] `M2` Standardized Validation & 8-Key `CommonErrorResponse`
- [x] `M3` Structured JSON Logging (`uat/prod/k8s/gcloud`), `X-Correlation-Id`, `traceId`, `spanId`
- [x] `M4` Actuator Health, Liveness, Readiness & Prometheus Metrics
- [x] `M5` 5 YAML Profiles + `.env.example` (Zero Hardcoded Secrets)
- [x] `M6` JPA Auditing (`createdAt`, `updatedAt`, `createdBy`, `updatedBy`) & Schema Management
- [x] `M7` Automated JUnit 5 + Mockito + MockMvc Suite (`>= 80%` Target)
- [x] `M8` `README.md`, `docs/SERVICE_GUIDE.md`, `docs/API_CATALOG.md`, `docs/ARCHITECTURE_PORTAL.html`

### 3.2 Selected Good-to-Haves
- [x] `G1` Authentication: `none`
- [x] `G2` Error Catalog Locale: `en`
- [x] `G6` Pagination for card listings
- [x] `G7` OpenAPI 3 + Scalar UI (`/v3/api-docs` & `/scalar`)
- [x] `G8` Full & Partial PII Log Masking (`logback-spring.xml` + `PiiMaskingUtil`)
- [x] `G9` Google Jib & 4-Env Ops (`Windows / Compose / K8s / GCloud`)
- [x] `G10` k6 Load Test Script (`scripts/k6-card-service-load-test.js`)

---

## 4. Non-Functional & Performance SLAs

| Metric | Target SLA | Measured Result |
| :--- | :--- | :--- |
| **Target Throughput** | `100 RPS` | `Pending live k6 run` |
| **P95 Latency** | `< 150 ms` | `Pending live k6 run` |
| **P99 Latency** | `< 250 ms` | `Pending live k6 run` |
| **Failure / Drop Rate** | `< 0.1%` | `Pending live k6 run` |
| **Test Coverage** | `>= 80%` | `Pending S5 verification` |

---

## 5. Interactive Phase Gate Log

| Gate | Phase | Status | User Confirmation | Date |
| :---: | :--- | :---: | :--- | :--- |
| **Gate 0** | Rapid Intake & Charter | `DONE` | `default` | `2026-12-15` |
| **Gate 1** | Architect Blueprint | `IN_PROGRESS` | `Auto-proceeding per default` | `2026-12-15` |
| **Gate 2** | Implementation & Tests | `PENDING` | `-` | `-` |
| **Gate 3** | Visual Docs & Animated Portal | `PENDING` | `-` | `-` |
| **Gate 4** | DevOps & Infra | `PENDING` | `-` | `-` |
| **Gate 5** | k6 Performance Certification | `PENDING` | `-` | `-` |
