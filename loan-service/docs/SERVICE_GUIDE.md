# 📖 Technical Service Guide: `loan-service`

## 1. Service Overview
`loan-service` is an independent Java 21 + Spring Boot 3.3.5 microservice (`com.amsidh.mvc.loan`) listening on port `8082`. It owns the complete loan lifecycle across three distinct product sub-services (`PERSONAL`, `HOME`, `CAR`), communicates synchronously with `account-service` (`:8081`) via an observed `RestClient`, and exchanges asynchronous JSON domain events over Apache Kafka (`loan.events.v1` and `account.events.v1`).

---

## 2. Loan Product Sub-Services Matrix

| Product (`LoanType`) | Sub-Service Bean | Annual Rate | Tenure Range | Max Principal | Processing Fee | Foreclosure Fee | Collateral Required |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `PERSONAL` | `PersonalLoanSubService` | `11.50%` | `6–60` months | `2,500,000.00` | `1.50%` | `2.00%` | No |
| `HOME` | `HomeLoanSubService` | `8.50%` | `12–360` months | `50,000,000.00` | `0.50%` | `0.00%` | Yes (`collateralReference`) |
| `CAR` | `CarLoanSubService` | `9.25%` | `12–84` months | `10,000,000.00` | `1.00%` | `1.00%` | Yes (`collateralReference`) |

**EMI Formula (`BigDecimal`, `RoundingMode.HALF_UP`)**:
`EMI = P * r * (1 + r)^n / ((1 + r)^n - 1)` where `r = annualRate / (12 * 100)`.

---

## 3. Environment Setup Runbooks

### 3.1 Local Windows Setup (PowerShell)
1. Ensure **JDK 21**, **Maven 3.9+**, and **MySQL 8** (schema `loan_db`) are available.
2. Copy `.env.example` to `.env` and update `DB_USERNAME` / `DB_PASSWORD`.
3. Run tests: `mvn clean test` (runs against isolated H2 `MODE=MySQL` with Kafka listener auto-startup disabled).
4. Start service: `.\scripts\run-local.ps1` (sets `JIB_SKIP=true`, `SPRING_PROFILES_ACTIVE=dev`).
5. Verify `/scalar` (`http://localhost:8082/scalar`) and `/actuator/health`.
6. Stop service: `.\scripts\stop-local.ps1`.

### 3.2 Docker Compose & Google Jib Setup
1. Local Docker build: `.\scripts\build-jib.ps1 -Mode local`.
2. Docker Hub push: set `DOCKER_USERNAME` and `DOCKER_PASSWORD`, then run `.\scripts\build-jib.ps1 -Mode push`.
3. Skip Jib on normal builds: set `JIB_SKIP=true` or `-Djib.skip=true`.
4. Launch stack: `docker compose up -d`.

### 3.3 Kubernetes Setup (`k8s/`)
1. Update `k8s/secret.yaml` and `k8s/deployment.yaml` image prefix (`${DOCKER_USERNAME}/loan-service:latest`).
2. Apply manifests: `kubectl apply -f k8s/`.
3. Verify readiness/liveness probes (`/actuator/health/readiness`, `/actuator/health/liveness`) and HPA (`2..8` replicas at 70% CPU).

### 3.4 Google Cloud Setup (`gcloud/`)
1. Authenticate: `gcloud auth login`.
2. Deploy to Cloud Run: `.\gcloud\deploy-cloudrun.ps1 -ProjectId <project> -Region asia-south1`.
3. Or deploy to GKE: `.\gcloud\deploy-gke.ps1 -ProjectId <project> -ClusterName <cluster> -Region asia-south1`.

---

## 4. Kafka Contracts & Dormancy Watch Flow
- **Outbound (`loan.events.v1`, key=`accountNumber`)**:
  - `LOAN_DISBURSED`: triggers `account-service` to credit the customer's bank account.
  - `EMI_PAID`: triggers `account-service` to refresh `lastActivityAt`.
  - `LOAN_CLOSED`: notifies downstream consumers upon final EMI or foreclosure.
- **Inbound (`account.events.v1`)**:
  - `ACCOUNT_STATUS_CHANGED`: if `accountStatus` is `DORMANT`, `FROZEN`, or `CLOSED`, `AccountEventConsumer` flags all `APPLIED`, `APPROVED`, or `DISBURSED` loans on that account with `accountWatchStatus = ACCOUNT_DORMANT_ALERT`, blocking any pending disbursement until resolved.
