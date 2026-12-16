# 🏗️ Architecture Blueprint: `account-service`

## 1. Bounded Context & Sub-Service Strategy
`account-service` (port `8081`, package `com.amsidh.mvc.account`) owns customer bank accounts, KYC lifecycle, account balances/transactions, and dormancy governance. It implements two clean product sub-services behind `AccountTypeSubService`:
- **Savings Account Sub-Service (`SAVINGS`)**: Minimum balance `1000.00`, zero overdraft, dormancy inactivity threshold `180` days, earns interest eligibility.
- **Current Account Sub-Service (`CURRENT`)**: Minimum balance `0.00`, default overdraft limit `50000.00`, dormancy inactivity threshold `90` days, tailored for business transactions.

## 2. High-Level Architecture (HLD)
```mermaid
flowchart LR
    Client(["API Gateway / Loan / Card Service"]) -->|"HTTPS + X-Correlation-Id + traceparent"| Filter["TraceabilityMdcFilter"]
    Filter --> Ctrl["AccountController (/api/v1/accounts)"]
    Ctrl --> Svc["AccountServiceImpl + Savings/Current Sub-Services"]
    Svc --> Repo["JPA Repositories (MySQL account_db)"]
    Svc -->|"Async Kafka JSON"| KafkaOut{{"account.events.v1"}}
    KafkaIn1{{"loan.events.v1"}} -->|"LoanEventConsumer"| Svc
    KafkaIn2{{"card.events.v1"}} -->|"CardEventConsumer"| Svc
```

## 3. Entity Relationship Diagram (ERD)
```mermaid
erDiagram
    BANK_ACCOUNT ||--|| CUSTOMER_KYC : "has KYC"
    BANK_ACCOUNT ||--o{ ACCOUNT_TRANSACTION : "records"

    BANK_ACCOUNT {
        bigint id PK
        varchar account_number UK
        varchar account_type "SAVINGS | CURRENT"
        varchar status "ACTIVE | INACTIVE | DORMANT | FROZEN | CLOSED"
        decimal balance
        decimal minimum_balance
        decimal overdraft_limit
        varchar currency
        timestamp last_activity_at
        varchar dormant_reason
    }
    CUSTOMER_KYC {
        bigint id PK
        bigint account_id FK
        varchar customer_id
        varchar full_name
        varchar email
        varchar phone
        date date_of_birth
        varchar pan_number
        varchar aadhaar_number
        varchar address
        varchar kyc_status "PENDING | VERIFIED | REJECTED"
        timestamp kyc_verified_at
    }
    ACCOUNT_TRANSACTION {
        bigint id PK
        varchar transaction_ref UK
        varchar account_number
        varchar txn_type "CREDIT | DEBIT"
        decimal amount
        decimal balance_after
        varchar channel
        varchar description
        timestamp txn_timestamp
    }
```

## 4. Kafka Event Contracts (Independent JSON Schema — No Shared Code)
- **Produces to `account.events.v1`** (`AccountDomainEvent`):
  - `eventId`, `eventType` (`ACCOUNT_CREATED`, `KYC_UPDATED`, `ACCOUNT_STATUS_CHANGED`), `accountNumber`, `accountType`, `accountStatus`, `kycStatus`, `customerId`, `occurredAt`, `correlationId`.
- **Consumes from `loan.events.v1`**:
  - `LOAN_DISBURSED` -> Credits account balance, records `ACCOUNT_TRANSACTION`, refreshes `lastActivityAt`.
  - `EMI_PAID` -> Refreshes `lastActivityAt` (keeps active account out of dormancy).
- **Consumes from `card.events.v1`**:
  - `CARD_TXN_AUTHORIZED` -> Debits account when `cardType == DEBIT` (if sufficient funds) and refreshes `lastActivityAt`.

## 5. Error Codes (`CommonErrorResponse`)
- `ERR_ACCOUNT_NOT_FOUND` (404)
- `ERR_DUPLICATE_ACCOUNT_KYC` (409)
- `ERR_ACCOUNT_DORMANT_OR_INACTIVE` (422)
- `ERR_INSUFFICIENT_FUNDS` (422)
- `ERR_INVALID_KYC_OR_STATE_TRANSITION` (400)
- `ERR_VALIDATION_FAILED` (400)
