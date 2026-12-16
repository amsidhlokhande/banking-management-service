# 🔌 `card-service` API & Event Catalog

Base URL: `http://localhost:8083` | Scalar OpenAPI UI: `http://localhost:8083/scalar`

---

## 1. REST Endpoints (`/api/v1/cards`)

### 1.1 Issue Card — `POST /api/v1/cards/issue` (`201 Created`)
Validates account eligibility & KYC via `account-service`, generates masked PAN + SHA-256 hash, initializes product limits in `INACTIVE` state, and publishes `CARD_ISSUED`.

```powershell
curl.exe -X POST http://localhost:8083/api/v1/cards/issue `
  -H "Content-Type: application/json" `
  -H "X-Correlation-Id: corr-issue-01" `
  -d '{"accountNumber":"ACC100001","cardType":"DEBIT","cardNetwork":"VISA","requestedDailyLimit":50000.00}'
```

### 1.2 Activate Card & Set PIN — `POST /api/v1/cards/{cardId}/activate` (`200 OK`)
Transitions `INACTIVE -> ACTIVE` and hashes the 4-digit PIN (`^\d{4}$`) with SHA-256.

```powershell
curl.exe -X POST http://localhost:8083/api/v1/cards/1/activate `
  -H "Content-Type: application/json" `
  -d '{"pin":"4321"}'
```

### 1.3 Update Card Status — `PATCH /api/v1/cards/{cardId}/status` (`200 OK`)
Freeze (`FROZEN`), Unblock (`FROZEN -> ACTIVE`), or permanently Block (`BLOCKED`, irreversible).

```powershell
curl.exe -X PATCH http://localhost:8083/api/v1/cards/1/status `
  -H "Content-Type: application/json" `
  -d '{"status":"FROZEN","reason":"Customer requested temporary freeze"}'
```

### 1.4 Authorize Transaction — `POST /api/v1/cards/{cardId}/authorize` (`200 OK`)
Validates `ACTIVE` + `pinSet`, verifies optional PIN, checks daily spend limit + `DEBIT` balance (or `CREDIT` `availableCredit`), persists `CardTransaction`, and publishes `CARD_TXN_AUTHORIZED`.

```powershell
curl.exe -X POST http://localhost:8083/api/v1/cards/1/authorize `
  -H "Content-Type: application/json" `
  -d '{"merchantName":"Amazon India","amount":2499.00,"pin":"4321"}'
```

### 1.5 Update Limits — `PATCH /api/v1/cards/{cardId}/limits` (`200 OK`)
Updates `dailyLimit` (and `creditLimit` for `CREDIT` cards) within sub-service maximum caps.

```powershell
curl.exe -X PATCH http://localhost:8083/api/v1/cards/1/limits `
  -H "Content-Type: application/json" `
  -d '{"dailyLimit":80000.00}'
```

### 1.6 Get Card Details & Recent Transactions — `GET /api/v1/cards/{cardId}` (`200 OK`)
Concurrently fetches masked card profile and latest 10 transactions via `tracedAsyncExecutor`.

```powershell
curl.exe http://localhost:8083/api/v1/cards/1
```

### 1.7 List Cards by Account — `GET /api/v1/cards/account/{accountNumber}` (`200 OK`)
Returns paginated `PageResponse<CardResponse>`.

```powershell
curl.exe "http://localhost:8083/api/v1/cards/account/ACC100001?page=0&size=10"
```

---

## 2. Kafka Topics & Schemas

| Direction | Topic | Event Types | Key | Behavior |
| :--- | :--- | :--- | :--- | :--- |
| **Publish** | `card.events.v1` | `CARD_ISSUED`, `CARD_STATUS_CHANGED`, `CARD_TXN_AUTHORIZED` | `accountNumber` | Consumed by `account-service` to debit/record activity |
| **Subscribe** | `account.events.v1` | `ACCOUNT_STATUS_CHANGED` | `accountNumber` | Auto-freezes active `DEBIT` cards if status is `DORMANT`, `FROZEN`, or `CLOSED` |

---

## 3. Standardized Error Codes (`CommonErrorResponse`)

| Error Code | HTTP Status | Description |
| :--- | :---: | :--- |
| `ERR_CARD_NOT_FOUND` | `404` | Card or linked account not found |
| `ERR_CARD_INVALID_STATE` | `422` | Invalid lifecycle state transition or card not `ACTIVE`/PIN-set |
| `ERR_CARD_LIMIT_EXCEEDED` | `422` | Daily spend limit, credit limit cap, or linked balance exceeded |
| `ERR_ACCOUNT_INELIGIBLE` | `422` | Account is not `ACTIVE` or KYC is not `VERIFIED` |
| `ERR_CARD_VALIDATION_FAILED` | `400` / `401` | DTO validation failure, malformed JSON, or invalid PIN |
| `ERR_ACCOUNT_SERVICE_UNAVAILABLE` | `503` | Upstream `account-service` timeout or 5xx error |
| `ERR_INTERNAL_SERVER_ERROR` | `500` | Unhandled server exception |
