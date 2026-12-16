# 🏗️ Architecture Blueprint: `card-service`

## 1. Bounded Context & Sub-Service Strategy
`card-service` (port `8083`, package `com.amsidh.mvc.card`) manages Debit and Credit card issuance, activation/PIN setup, freeze/block controls, limit management, and transaction authorizations. It implements two product sub-services behind `CardProductSubService`:
- **Debit Card Sub-Service (`DEBIT`)**: Linked directly to Savings/Current balance; max daily limit `100,000.00`; zero revolving credit limit; auto-frozen when linked account enters `DORMANT`/`FROZEN`/`CLOSED`.
- **Credit Card Sub-Service (`CREDIT`)**: Revolving credit line (`creditLimit` up to `1,000,000.00`, `availableCredit` tracked on authorization); daily limit up to `300,000.00`; requires `VERIFIED` KYC on primary account.

## 2. High-Level Architecture (HLD)
```mermaid
flowchart LR
    Client(["API Gateway / POS / Mobile App"]) -->|"HTTPS + X-Correlation-Id + traceparent"| Filter["TraceabilityMdcFilter"]
    Filter --> Ctrl["CardController (/api/v1/cards)"]
    Ctrl --> Svc["CardServiceImpl + Debit/Credit Sub-Services"]
    Svc -->|"Observed RestClient: GET /validation"| AccSvc["account-service (:8081)"]
    Svc --> Repo["JPA Repositories (MySQL card_db)"]
    Svc -->|"Async Kafka JSON"| KafkaOut{{"card.events.v1"}}
    KafkaIn{{"account.events.v1"}} -->|"AccountEventConsumer"| Svc
```

## 3. Entity Relationship Diagram (ERD)
```mermaid
erDiagram
    BANK_CARD ||--o{ CARD_TRANSACTION : "authorizes"

    BANK_CARD {
        bigint id PK
        varchar card_number_masked
        varchar card_last4
        varchar card_hash UK
        varchar account_number
        varchar customer_id
        varchar card_type "DEBIT | CREDIT"
        varchar card_network "VISA | MASTERCARD | RUPAY"
        varchar status "INACTIVE | ACTIVE | FROZEN | BLOCKED | EXPIRED"
        varchar pin_hash
        int expiry_month
        int expiry_year
        decimal daily_limit
        decimal credit_limit
        decimal available_credit
        decimal daily_spent_amount
    }
    CARD_TRANSACTION {
        bigint id PK
        varchar txn_ref UK
        bigint card_id FK
        varchar account_number
        varchar card_type
        varchar merchant_name
        decimal amount
        varchar status "AUTHORIZED | DECLINED"
        varchar decline_reason
        timestamp authorized_at
    }
```

## 4. Inter-Service REST & Kafka Contracts
- **Sync REST (`AccountServiceClient` using `RestClient`)**:
  - Calls `GET ${ACCOUNT_SERVICE_URL}/api/v1/accounts/{accountNumber}/validation` propagating `X-Correlation-Id` and W3C `traceparent`.
  - Enforces account `ACTIVE` and KYC `VERIFIED` before card issuance or debit authorization.
- **Produces to `card.events.v1`** (`CardDomainEvent`):
  - `CARD_ISSUED`, `CARD_STATUS_CHANGED`, `CARD_TXN_AUTHORIZED` -> includes `cardId`, `cardType`, `accountNumber`, `amount`, `cardStatus`, `occurredAt`, `correlationId`.
- **Consumes from `account.events.v1`**:
  - `ACCOUNT_STATUS_CHANGED` -> if `accountStatus` is `DORMANT`, `FROZEN`, or `CLOSED`, freezes active `DEBIT` cards for that `accountNumber`.

## 5. Error Codes (`CommonErrorResponse`)
- `ERR_CARD_NOT_FOUND` (404)
- `ERR_CARD_INVALID_STATE` (422)
- `ERR_CARD_LIMIT_EXCEEDED` (422)
- `ERR_CARD_VALIDATION_FAILED` (400)
- `ERR_ACCOUNT_SERVICE_UNAVAILABLE` (503)
- `ERR_ACCOUNT_INELIGIBLE` (422)
