# 📖 Service Guide: `account-service`

## 1. Service Overview
`account-service` (`com.amsidh.mvc.account`, port `8081`) manages customer bank accounts (`SAVINGS`, `CURRENT`), KYC verification, monetary ledger transactions (`BigDecimal` with `RoundingMode.HALF_UP`), dormancy governance, and inter-service eligibility validation for `loan-service` and `card-service`.

---

## 2. Sub-Service Policy Matrix (`AccountTypePolicySubService`)

| Account Type | Implementation Bean | Minimum Balance | Default Overdraft Limit | Dormancy Threshold |
| :--- | :--- | :---: | :---: | :---: |
| `SAVINGS` | `SavingsAccountSubService` | `1000.00 INR` | `0.00 INR` | `180 days` |
| `CURRENT` | `CurrentAccountSubService` | `0.00 INR` | `50000.00 INR` | `90 days` |

`AccountServiceImpl` maps all `AccountTypePolicySubService` beans into an immutable `Map<AccountType, AccountTypePolicySubService>` at startup.

---

## 3. Environment Setup Runbooks

### 3.1 Local Windows Setup (`PowerShell`)
1. Ensure JDK 21, Maven 3.9+, and local MySQL 8 (`account_db`) + Kafka (`localhost:9092`) are available if running `dev` profile.
2. Copy `.env.example` to `.env` and review values.
3. Run tests (isolated H2 in MySQL compatibility mode, Kafka auto-startup disabled):
   ```powershell
   mvn clean test
   ```
4. Launch locally:
   ```powershell
   $env:JIB_SKIP = "true"
   mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```
5. Verify endpoints:
   - Scalar API Reference: `http://localhost:8081/scalar`
   - OpenAPI Spec: `http://localhost:8081/v3/api-docs`
   - Health: `http://localhost:8081/actuator/health`

### 3.2 Docker Compose Setup
1. Build local Docker image via Jib:
   ```powershell
   $env:DOCKER_USERNAME = "amsidh"
   $env:JIB_SKIP = "false"
   mvn clean package -Pdocker-local
   ```
2. Start MySQL 8, Apache Kafka (KRaft), and `account-service`:
   ```powershell
   docker compose up -d
   docker compose logs -f account-service
   ```
3. Tear down stack:
   ```powershell
   docker compose down -v
   ```

### 3.3 Kubernetes Setup (`k8s/`)
1. Update `k8s/secret.yaml` and image reference in `k8s/deployment.yaml` for your registry.
2. Apply manifests in order (or all together):
   ```powershell
   kubectl apply -f k8s/namespace.yaml
   kubectl apply -f k8s/configmap.yaml
   kubectl apply -f k8s/secret.yaml
   kubectl apply -f k8s/deployment.yaml
   kubectl apply -f k8s/service.yaml
   kubectl apply -f k8s/hpa.yaml
   ```
3. Verify readiness & liveness probes:
   ```powershell
   kubectl get pods -n banking-platform
   kubectl describe deployment account-service -n banking-platform
   ```

### 3.4 Google Cloud Setup (`gcloud/`)
1. Authenticate and configure project:
   ```powershell
   gcloud auth login
   gcloud config set project <GCP_PROJECT_ID>
   ```
2. Push container image to Docker Hub (or Artifact Registry):
   ```powershell
   $env:DOCKER_USERNAME = "<user>"
   $env:DOCKER_PASSWORD = "<token>"
   .\scripts\build-jib.ps1 -Mode push
   ```
3. Deploy to Cloud Run or GKE:
   ```powershell
   .\gcloud\deploy-cloudrun.ps1 -ProjectId <GCP_PROJECT_ID> -Region asia-south1
   # OR
   .\gcloud\deploy-gke.ps1 -ProjectId <GCP_PROJECT_ID> -ClusterName banking-gke-cluster -Zone asia-south1-a
   ```

---

## 4. Kafka Event Integration (Decoupled JSON Strings)

All Kafka messages use `StringSerializer` / `StringDeserializer` with `spring.json.add.type.headers=false` and Jackson `ObjectMapper` deserialization (`@JsonIgnoreProperties(ignoreUnknown = true)`), ensuring zero shared class coupling across repositories.

| Direction | Topic | Event Types | Behavior |
| :--- | :--- | :--- | :--- |
| **Publish** | `account.events.v1` | `ACCOUNT_CREATED`, `KYC_UPDATED`, `ACCOUNT_STATUS_CHANGED` | Includes `X-Correlation-Id` and W3C `traceparent` headers |
| **Consume** | `loan.events.v1` | `LOAN_DISBURSED`, `EMI_PAID` | Credits disbursement amount (`LOAN_EVENT`) and refreshes `lastActivityAt` |
| **Consume** | `card.events.v1` | `CARD_TXN_AUTHORIZED` | Debits `DEBIT` card transactions (`CARD_EVENT`) and refreshes `lastActivityAt` |
