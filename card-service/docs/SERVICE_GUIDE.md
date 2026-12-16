# 📖 `card-service` Complete Technical & Operations Guide

## 1. Service Overview
- **Service Name**: `card-service`
- **Port**: `8083`
- **Base Package**: `com.amsidh.mvc.card`
- **Database**: MySQL 8 (`card_db`) in `dev`/`uat`/`prod`; H2 (`MODE=MySQL`) in `test`
- **External REST Dependency**: `account-service` (`${ACCOUNT_SERVICE_URL:http://localhost:8081}`)
- **Kafka Topics**:
  - Produces to `card.events.v1` (`CARD_ISSUED`, `CARD_STATUS_CHANGED`, `CARD_TXN_AUTHORIZED`)
  - Consumes from `account.events.v1` (`ACCOUNT_STATUS_CHANGED` -> auto-freezes active `DEBIT` cards on `DORMANT`/`FROZEN`/`CLOSED`)

---

## 2. Card Product Sub-Services (`CardProductSubService`)
| Product | Default Daily Limit | Max Daily Limit | Default Credit Limit | Max Credit Limit | Authorization Source |
| :--- | ---: | ---: | ---: | ---: | :--- |
| `DEBIT` (`DebitCardSubService`) | `50,000.00` | `100,000.00` | `0.00` | `0.00` | Live account balance via `AccountServiceClient` |
| `CREDIT` (`CreditCardSubService`) | `100,000.00` | `300,000.00` | `200,000.00` | `1,000,000.00` | Revolving `availableCredit` ledger |

---

## 3. Environment Setup Runbooks

### 3.1 Windows Local Development
1. Ensure JDK 21, Maven 3.9+, MySQL 8 (port `3306`, schema `card_db`), and Kafka (`localhost:9092`) are running, or use `docker compose up -d mysql kafka`.
2. Copy `.env.example` to `.env` and export needed variables:
   ```powershell
   $env:DB_URL = "jdbc:mysql://localhost:3306/card_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true"
   $env:DB_USERNAME = "root"
   $env:DB_PASSWORD = "changeme"
   $env:ACCOUNT_SERVICE_URL = "http://localhost:8081"
   $env:KAFKA_BOOTSTRAP_SERVERS = "localhost:9092"
   ```
3. Run tests: `mvn clean test`
4. Start service: `.\scripts\run-local.ps1`
5. Verify Scalar UI (`http://localhost:8083/scalar`) and Health (`http://localhost:8083/actuator/health`).

### 3.2 Docker Compose
1. Build the local Docker image via Google Jib:
   ```powershell
   .\scripts\build-jib.ps1 -Mode local
   ```
2. Launch MySQL 8, Apache Kafka (KRaft), and `card-service`:
   ```powershell
   docker compose up -d
   docker compose logs -f card-service
   ```
3. To skip Jib during regular Maven builds, set `$env:JIB_SKIP = "true"` or pass `-Djib.skip=true`.

### 3.3 Kubernetes (`k8s/`)
1. Push image with Jib (`$env:DOCKER_USERNAME`, `$env:DOCKER_PASSWORD`, `.\scripts\build-jib.ps1 -Mode push`).
2. Update `k8s/secret.yaml` and image name in `k8s/deployment.yaml`.
3. Apply manifests:
   ```powershell
   kubectl apply -f k8s/
   kubectl get all -n banking-core
   ```

### 3.4 Google Cloud (Cloud Run & GKE)
- **Cloud Run**:
  ```powershell
  .\gcloud\deploy-cloudrun.ps1 -ProjectId "my-gcp-project" -Region "asia-south1"
  ```
- **GKE**:
  ```powershell
  .\gcloud\deploy-gke.ps1 -ProjectId "my-gcp-project" -Zone "asia-south1-a" -ClusterName "banking-core-gke"
  ```

---

## 4. Observability & Security Checklist
- Every HTTP request gets `X-Correlation-Id` and `X-Trace-Id` headers via `TraceabilityMdcFilter`.
- `CardServiceImpl.getCardDetails` executes parallel repository queries via `CompletableFuture.supplyAsync(..., tracedAsyncExecutor)` with full MDC + OTel context propagation.
- `PiiMaskingUtil` masks secrets/PINs (`***MASKED***`), emails, phones, and card/account numbers; `logback-spring.xml` enforces regex masking on all console/JSON logs.
