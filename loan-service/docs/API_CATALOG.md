# 🔌 API & Event Catalog: `loan-service`

- **Base URL (Local)**: `http://localhost:8082`
- **Interactive Scalar UI**: `http://localhost:8082/scalar`
- **OpenAPI 3 Spec**: `http://localhost:8082/v3/api-docs`

---

## 1. REST Endpoints (`/api/v1/loans`)

### 1.1 Apply for Loan (`POST /api/v1/loans/apply`)
Validates account & KYC eligibility with `account-service`, checks product limits/collateral via `PersonalLoanSubService` / `HomeLoanSubService` / `CarLoanSubService`, computes EMI & processing fee, and saves status `APPLIED`.

```powershell
curl.exe -X POST http://localhost:8082/api/v1/loans/apply `
  -H "Content-Type: application/json" `
  -H "X-Correlation-Id: demo-corr-001" `
  -d '{"accountNumber":"ACC-100001","customerId":"CUST-1001","loanType":"PERSONAL","principalAmount":250000.00,"tenureMonths":24}'
```

### 1.2 Disburse Loan (`POST /api/v1/loans/{loanNumber}/disburse`)
Verifies the loan is `APPLIED` or `APPROVED`, not under `ACCOUNT_DORMANT_ALERT`, re-validates account eligibility, transitions to `DISBURSED`, and emits `LOAN_DISBURSED` to `loan.events.v1`.

```powershell
curl.exe -X POST http://localhost:8082/api/v1/loans/LN-1234567890AB/disburse `
  -H "X-Correlation-Id: demo-corr-002"
```

### 1.3 Repay Monthly EMI (`POST /api/v1/loans/{loanNumber}/repay-emi`)
Splits EMI into monthly interest & principal components, decrements `outstandingPrincipal` & `remainingEmis`, closes the loan automatically when `remainingEmis == 0`, records `LoanRepayment`, and emits `EMI_PAID` (plus `LOAN_CLOSED` on final EMI).

```powershell
curl.exe -X POST http://localhost:8082/api/v1/loans/LN-1234567890AB/repay-emi `
  -H "Content-Type: application/json" `
  -d '{"paymentChannel":"AUTO_DEBIT","remarks":"Monthly EMI"}'
```

### 1.4 Foreclose Loan (`POST /api/v1/loans/{loanNumber}/foreclose`)
Closes a `DISBURSED` loan early by computing `outstandingPrincipal + subService.foreclosureFee`, saves a `FORECLOSURE` repayment record, and emits `LOAN_CLOSED`.

```powershell
curl.exe -X POST http://localhost:8082/api/v1/loans/LN-1234567890AB/foreclose
```

### 1.5 Get Loan Details (`GET /api/v1/loans/{loanNumber}`)
Fetches loan summary, foreclosure estimate, and full repayment history concurrently via `CompletableFuture.supplyAsync(..., tracedAsyncExecutor)`.

```powershell
curl.exe http://localhost:8082/api/v1/loans/LN-1234567890AB
```

### 1.6 List Loans by Account (`GET /api/v1/loans/account/{accountNumber}?page=0&size=20`)
Returns a paginated `PageResponse<LoanSummaryResponse>` sorted by `createdAt` descending.

```powershell
curl.exe "http://localhost:8082/api/v1/loans/account/ACC-100001?page=0&size=20"
```

---

## 2. Standardized 8-Key Error Envelope (`CommonErrorResponse`)

All errors return: `timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId` (plus optional `remediationHint` and `validationErrors`).

| Error Code | HTTP Status | Trigger |
| :--- | :---: | :--- |
| `ERR_LOAN_VALIDATION_FAILED` | `400` | Bean validation failure, invalid principal/tenure, missing collateral for `HOME`/`CAR` |
| `ERR_LOAN_NOT_FOUND` | `404` | Unknown `loanNumber` |
| `ERR_LOAN_INVALID_STATE` | `422` | Invalid lifecycle transition (e.g. repaying/foreclosing a `CLOSED` or `APPLIED` loan) |
| `ERR_ACCOUNT_INELIGIBLE` | `422` | Account missing, dormant/frozen, KYC unverified, owner mismatch, or `ACCOUNT_DORMANT_ALERT` |
| `ERR_ACCOUNT_SERVICE_UNAVAILABLE` | `503` | `account-service` unreachable or returning 5xx |
| `ERR_INTERNAL_SERVER_ERROR` | `500` | Unhandled server error |
