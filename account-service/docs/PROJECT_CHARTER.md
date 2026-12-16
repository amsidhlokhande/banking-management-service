# 🧭 Project Charter: `account-service`

- **Status**: `ACTIVE`
- **Last Updated**: `2026-12-15`
- **Interactive Mode**: `1-2 Word Rapid Driver` (`default` confirmed)

---

## 1. Core Decisions (Captured in Phase 0 Intake)

| Decision | Selected Choice | Notes / Overrides |
| :--- | :--- | :--- |
| **Project / Domain Name** | `account-service` | Core Banking Account & KYC Management (`SAVINGS`, `CURRENT` sub-services) on `:8081` |
| **Architecture Style** | `Independent Microservice Repo` | Zero shared code; REST + Kafka communication only |
| **Tech Stack & Standard** | `Java 21 + Spring Boot 3.3.5 (com.amsidh.mvc.account)` | Compliant with `.agents/JAVA_SPRING_BOOT_STANDARD.md` |
| **Primary DB & Cache** | `MySQL 8 (account_db)` + `H2 (test)` | Isolated MySQL schema per service; no Redis to keep simple |
| **Async / Event Messaging** | `Apache Kafka (JSON)` | Publishes `account.events.v1`; consumes `loan.events.v1`, `card.events.v1` |
| **Feature Pack Level** | `standard + banking-core` | Must-Haves M1–M8 + Scalar, OTel, PII Masking, Jib, 4-Env Ops, k6 |
| **Deployment Target** | `Windows + Docker Compose + Kubernetes + GCloud` | Full 4-environment setup + Jib containerization |

---

## 2. Domain Scope

### 2.1 Core Entities / Resources
- `BankAccount`: `id`, `accountNumber` (unique), `accountType` (`SAVINGS`, `CURRENT`), `status` (`ACTIVE`, `INACTIVE`, `DORMANT`, `FROZEN`, `CLOSED`), `balance` (`BigDecimal`), `overdraftLimit` (`BigDecimal`), `minimumBalance` (`BigDecimal`), `currency`, `lastActivityAt`, `dormantReason`, plus `BaseAuditEntity` (`createdAt`, `updatedAt`, `createdBy`, `updatedBy`).
- `CustomerKyc`: `id`, `customerId`, `fullName`, `email`, `phone`, `dateOfBirth`, `panNumber`, `aadhaarNumber`, `address`, `kycStatus` (`PENDING`, `VERIFIED`, `REJECTED`), `kycVerifiedAt`, one-to-one with `BankAccount`.
- `AccountTransaction`: `id`, `transactionRef`, `accountNumber`, `txnType` (`CREDIT`, `DEBIT`), `amount`, `balanceAfter`, `channel` (`BRANCH`, `API`, `LOAN_EVENT`, `CARD_EVENT`), `description`, `txnTimestamp`.

### 2.2 Core API Endpoints & Events
| Type | Method / Topic | Path / Channel | Purpose | Sync / Async |
| :--- | :--- | :--- | :--- | :--- |
| `REST` | `POST` | `/api/v1/accounts` | Create Savings/Current account with full KYC validation | `Sync` |
| `REST` | `PUT` | `/api/v1/accounts/{accountNumber}/kyc` | Update & validate customer KYC details | `Sync` |
| `REST` | `POST` | `/api/v1/accounts/{accountNumber}/transactions` | Deposit/Withdraw with sub-service rules & activity update | `Sync` |
| `REST` | `PATCH` | `/api/v1/accounts/{accountNumber}/dormancy` | Mark account DORMANT/INACTIVE or reactivate to ACTIVE | `Sync` |
| `REST` | `POST` | `/api/v1/accounts/dormancy/sweep` | Sweep inactive accounts (exceeding threshold days) to DORMANT | `Sync` |
| `REST` | `GET` | `/api/v1/accounts/{accountNumber}` | Get account + KYC summary (async-enriched with recent txns) | `Sync` |
| `REST` | `GET` | `/api/v1/accounts` | List/search accounts with pagination | `Sync` |
| `REST` | `GET` | `/api/v1/accounts/{accountNumber}/validation` | Inter-service validation contract for Loan/Card services | `Sync` |
| `EVENT` | `PUB` | `account.events.v1` | `ACCOUNT_CREATED`, `KYC_UPDATED`, `ACCOUNT_STATUS_CHANGED` | `Async` |
| `EVENT` | `SUB` | `loan.events.v1` | Credit account on `LOAN_DISBURSED`, record activity on `EMI_PAID` | `Async` |
| `EVENT` | `SUB` | `card.events.v1` | Debit/record activity on `CARD_TXN_AUTHORIZED` | `Async` |

---

## 3. Active Feature Commitments

### 3.1 Universal Must-Haves (Always Active)
- [x] `M1` Clean Layered Architecture (`com.amsidh.mvc.account`)
- [x] `M2` Standardized Validation & 8-Key `CommonErrorResponse`
- [x] `M3` Structured JSON Logging (`uat/prod/k8s/gcloud`), `X-Correlation-Id`, `traceId`, `spanId`
- [x] `M4` Actuator Health, Liveness, Readiness & Prometheus Metrics
- [x] `M5` 5 YAML Profiles + `.env.example` (Zero Hardcoded Secrets)
- [x] `M6` JPA Auditing (`createdAt`, `updatedAt`, `createdBy`, `updatedBy`) & Schema Management
- [x] `M7` Automated JUnit 5 + Mockito + MockMvc Suite (`>= 80%` Target)
- [x] `M8` `README.md`, `docs/SERVICE_GUIDE.md`, `docs/API_CATALOG.md`, `docs/ARCHITECTURE_PORTAL.html`

### 3.2 Selected Good-to-Haves
- [x] `G1` Authentication: `none` (OpenAPI-ready for simplicity)
- [x] `G2` Error Catalog Locale: `en`
- [x] `G6` Pagination for account listing
- [x] `G7` OpenAPI 3 + Scalar UI (`/v3/api-docs` & `/scalar`)
- [x] `G8` Full & Partial PII Log Masking (`logback-spring.xml` + `PiiMaskingUtil`)
- [x] `G9` Google Jib (`DOCKER_USERNAME`/`PASSWORD`/`JIB_SKIP`) & 4-Env Ops (`Windows / Compose / K8s / GCloud`)
- [x] `G10` k6 Load Test Script (`scripts/k6-account-service-load-test.js`)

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
