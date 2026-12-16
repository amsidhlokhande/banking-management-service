# 🏗️ Architecture Blueprint: `loan-service`

## 1. Bounded Context & Sub-Service Strategy
`loan-service` (port `8082`, package `com.amsidh.mvc.loan`) manages personal, home, and car loan applications, EMI calculations, disbursements, repayments, and foreclosures. It implements three product sub-services behind `LoanProductSubService`:
- **Personal Loan Sub-Service (`PERSONAL`)**: Unsecured, `11.50%` annual rate, tenure `6–60` months, max amount `2,500,000.00`, `2%` foreclosure fee.
- **Home Loan Sub-Service (`HOME`)**: Secured (requires property `collateralReference`), `8.50%` annual rate, tenure `12–360` months, max amount `50,000,000.00`, `0%` foreclosure fee.
- **Car Loan Sub-Service (`CAR`)**: Secured (requires vehicle `collateralReference`), `9.25%` annual rate, tenure `12–84` months, max amount `10,000,000.00`, `1%` foreclosure fee.

## 2. High-Level Architecture (HLD)
```mermaid
flowchart LR
    Client(["API Gateway / Customer App"]) -->|"HTTPS + X-Correlation-Id + traceparent"| Filter["TraceabilityMdcFilter"]
    Filter --> Ctrl["LoanController (/api/v1/loans)"]
    Ctrl --> Svc["LoanServiceImpl + Personal/Home/Car Sub-Services"]
    Svc -->|"Observed RestClient: GET /validation"| AccSvc["account-service (:8081)"]
    Svc --> Repo["JPA Repositories (MySQL loan_db)"]
    Svc -->|"Async Kafka JSON"| KafkaOut{{"loan.events.v1"}}
    KafkaIn{{"account.events.v1"}} -->|"AccountEventConsumer"| Svc
```

## 3. Entity Relationship Diagram (ERD)
```mermaid
erDiagram
    LOAN_APPLICATION ||--o{ LOAN_REPAYMENT : "receives"

    LOAN_APPLICATION {
        bigint id PK
        varchar loan_number UK
        varchar account_number
        varchar customer_id
        varchar loan_type "PERSONAL | HOME | CAR"
        varchar status "APPLIED | APPROVED | DISBURSED | REJECTED | CLOSED"
        decimal principal_amount
        decimal interest_rate_annual
        int tenure_months
        decimal emi_amount
        decimal outstanding_principal
        int remaining_emis
        decimal processing_fee
        varchar collateral_reference
        varchar account_watch_status
    }
    LOAN_REPAYMENT {
        bigint id PK
        varchar repayment_ref UK
        varchar loan_number
        int installment_number
        decimal amount_paid
        decimal principal_component
        decimal interest_component
        varchar repayment_type "EMI | FORECLOSURE"
        timestamp paid_at
    }
```

## 4. Inter-Service REST & Kafka Contracts
- **Sync REST (`AccountServiceClient` using `RestClient`)**:
  - Calls `GET ${ACCOUNT_SERVICE_URL}/api/v1/accounts/{accountNumber}/validation` propagating `X-Correlation-Id` and W3C `traceparent`.
  - Rejects loan application/disbursement if account is missing, not `ACTIVE`, or KYC is not `VERIFIED`.
- **Produces to `loan.events.v1`** (`LoanDomainEvent`):
  - `LOAN_DISBURSED`, `EMI_PAID`, `LOAN_CLOSED` -> carries `loanNumber`, `accountNumber`, `loanType`, `amount`, `occurredAt`, `correlationId`.
- **Consumes from `account.events.v1`**:
  - `ACCOUNT_STATUS_CHANGED` -> if status becomes `DORMANT`/`FROZEN`/`CLOSED`, marks active/applied loans `accountWatchStatus = ACCOUNT_DORMANT_ALERT`.

## 5. Error Codes (`CommonErrorResponse`)
- `ERR_LOAN_NOT_FOUND` (404)
- `ERR_LOAN_VALIDATION_FAILED` (400)
- `ERR_LOAN_INVALID_STATE` (422)
- `ERR_ACCOUNT_SERVICE_UNAVAILABLE` (503)
- `ERR_ACCOUNT_INELIGIBLE` (422)
