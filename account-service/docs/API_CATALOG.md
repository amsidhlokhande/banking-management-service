# 🔌 API Catalog: `account-service`

- **Base URL**: `http://localhost:8081`
- **Interactive UI**: `http://localhost:8081/scalar`
- **OpenAPI JSON**: `http://localhost:8081/v3/api-docs`
- **Trace Headers**: `X-Correlation-Id` (auto-generated if omitted) and `traceparent` (W3C OpenTelemetry)

---

## 1. Endpoints Summary

| # | Method | Path | Purpose | Status Codes |
| :-: | :--- | :--- | :--- | :--- |
| 1 | `POST` | `/api/v1/accounts` | Open `SAVINGS` or `CURRENT` account with KYC | `201`, `400`, `409` |
| 2 | `PUT` | `/api/v1/accounts/{accountNumber}/kyc` | Update & verify customer KYC details | `200`, `400`, `404`, `409` |
| 3 | `POST` | `/api/v1/accounts/{accountNumber}/transactions` | Execute `CREDIT` or `DEBIT` transaction | `201`, `400`, `404`, `409`, `422` |
| 4a | `PATCH` | `/api/v1/accounts/{accountNumber}/dormancy` | Mark `DORMANT`/`INACTIVE`/`FROZEN`/`CLOSED` or reactivate `ACTIVE` | `200`, `400`, `404` |
| 4b | `POST` | `/api/v1/accounts/dormancy/sweep?inactiveDays=180` | Sweep inactive `ACTIVE` accounts into `DORMANT` | `200`, `400` |
| 5a | `GET` | `/api/v1/accounts/{accountNumber}` | Get account + masked KYC + async-enriched recent transactions | `200`, `404` |
| 5b | `GET` | `/api/v1/accounts?status=&page=0&size=20` | Paginated list of accounts | `200`, `400` |
| 6 | `GET` | `/api/v1/accounts/{accountNumber}/validation` | Inter-service validation contract for `loan-service` / `card-service` | `200`, `404` |

---

## 2. Sample Payloads & cURL / PowerShell Commands

### 1. Open Bank Account (`POST /api/v1/accounts`)
```bash
curl -X POST http://localhost:8081/api/v1/accounts \
  -H "Content-Type: application/json" \
  -H "X-Correlation-Id: demo-open-001" \
  -d '{
    "accountType": "SAVINGS",
    "fullName": "Priya Nair",
    "email": "priya.nair@example.com",
    "phone": "+919876543210",
    "dateOfBirth": "1994-08-15",
    "panNumber": "FGHIJ5678K",
    "aadhaarNumber": "987654321098",
    "address": "HSR Layout, Bengaluru",
    "initialDeposit": 5000.00
  }'
```

### 2. Update & Verify KYC (`PUT /api/v1/accounts/{accountNumber}/kyc`)
```bash
curl -X PUT http://localhost:8081/api/v1/accounts/ACC123456789012/kyc \
  -H "Content-Type: application/json" \
  -d '{
    "email": "priya.nair@example.com",
    "phone": "+919876543210",
    "address": "Koramangala, Bengaluru",
    "kycStatus": "VERIFIED"
  }'
```

### 3. Process Transaction (`POST /api/v1/accounts/{accountNumber}/transactions`)
```bash
curl -X POST http://localhost:8081/api/v1/accounts/ACC123456789012/transactions \
  -H "Content-Type: application/json" \
  -d '{
    "txnType": "CREDIT",
    "amount": 2500.00,
    "channel": "API",
    "description": "Salary deposit"
  }'
```

### 4. Dormancy Update & Sweep
```bash
curl -X PATCH http://localhost:8081/api/v1/accounts/ACC123456789012/dormancy \
  -H "Content-Type: application/json" \
  -d '{"targetStatus": "DORMANT", "reason": "No activity for 180 days"}'

curl -X POST "http://localhost:8081/api/v1/accounts/dormancy/sweep?inactiveDays=180"
```

### 5. Fetch Account Details & List Accounts
```bash
curl -s http://localhost:8081/api/v1/accounts/ACC123456789012
curl -s "http://localhost:8081/api/v1/accounts?page=0&size=20"
```

### 6. Inter-Service Validation (`GET /api/v1/accounts/{accountNumber}/validation`)
```bash
curl -s http://localhost:8081/api/v1/accounts/ACC123456789012/validation
```
Sample response:
```json
{
  "timestamp": "2026-12-15T12:30:00Z",
  "status": 200,
  "message": "Account validation completed",
  "data": {
    "accountNumber": "ACC123456789012",
    "customerId": "CUST-A1B2C3D4",
    "fullName": "Priya Nair",
    "accountType": "SAVINGS",
    "accountStatus": "ACTIVE",
    "kycStatus": "VERIFIED",
    "balance": 7500.00,
    "overdraftLimit": 0.00,
    "eligibleForLoan": true,
    "eligibleForCard": true
  },
  "correlationId": "demo-val-001"
}
```

---

## 3. Standard Error Response Envelope (`CommonErrorResponse`)

All error responses return these 8 required keys (plus optional `remediationHint` and `validationErrors`):
```json
{
  "timestamp": "2026-12-15T12:31:00Z",
  "status": 404,
  "error": "NOT_FOUND",
  "errorCode": "ERR_ACCOUNT_NOT_FOUND",
  "message": "Account not found for accountNumber=***********9999",
  "service": "account-service",
  "path": "/api/v1/accounts/ACC999999999999",
  "correlationId": "corr-404-check",
  "remediationHint": "Verify the accountNumber and retry."
}
```

| Error Code | HTTP | Trigger |
| :--- | :---: | :--- |
| `ERR_ACCOUNT_NOT_FOUND` | `404` | Unknown `accountNumber` |
| `ERR_DUPLICATE_ACCOUNT_KYC` | `409` | Duplicate PAN or email address |
| `ERR_DUPLICATE_TRANSACTION` | `409` | Duplicate `transactionRef` |
| `ERR_ACCOUNT_DORMANT_OR_INACTIVE` | `422` | Transaction attempted on non-`ACTIVE` account |
| `ERR_INSUFFICIENT_FUNDS` | `422` | Debit violates Savings min balance or Current overdraft limit |
| `ERR_INVALID_KYC_OR_STATE_TRANSITION` | `400` | Invalid deposit, negative days, closed account change, or reactivation without `VERIFIED` KYC |
| `ERR_VALIDATION_FAILED` | `400` | Bean validation or malformed JSON payload |
| `ERR_INTERNAL_SERVER_ERROR` | `500` | Unexpected unhandled exception |
