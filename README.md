# 🏦 Banking Management System — Independent Microservices Ecosystem

Three **100% independent Java 21 + Spring Boot 3.3.5 microservice repositories** with **zero shared code**, communicating exclusively via **REST (`RestClient` with Micrometer + OpenTelemetry)** and **Apache Kafka (`*.events.v1` JSON events)**.

> 🎬 **Unified Interactive Service Mesh & Business Portal**: Open **[`docs/ARCHITECTURE_PORTAL.html`](docs/ARCHITECTURE_PORTAL.html)** in any browser for the **complete multi-service mesh diagram**, **5 animated end-to-end banking flow movies**, **real-world customer Request/Response journeys**, **top global search (`Ctrl+K`)**, and **live Kubernetes E2E verification evidence** ([`docs/e2e-test-evidence/E2E_TEST_REPORT.md`](docs/e2e-test-evidence/E2E_TEST_REPORT.md)).

---

## 📦 Independent Microservice Repositories

| Service Repo | Port | Package | Sub-Services | Database | Kafka Topics | Portal & Docs |
| :--- | :---: | :--- | :--- | :--- | :--- | :--- |
| **[`account-service/`](account-service/README.md)** | `8081` | `com.amsidh.mvc.account` | `SAVINGS`, `CURRENT` | MySQL `account_db` | **Pub:** `account.events.v1`<br>**Sub:** `loan.events.v1`, `card.events.v1` | [Portal](account-service/docs/ARCHITECTURE_PORTAL.html) • [API Catalog](account-service/docs/API_CATALOG.md) |
| **[`loan-service/`](loan-service/README.md)** | `8082` | `com.amsidh.mvc.loan` | `PERSONAL`, `HOME`, `CAR` | MySQL `loan_db` | **Pub:** `loan.events.v1`<br>**Sub:** `account.events.v1` | [Portal](loan-service/docs/ARCHITECTURE_PORTAL.html) • [API Catalog](loan-service/docs/API_CATALOG.md) |
| **[`card-service/`](card-service/README.md)** | `8083` | `com.amsidh.mvc.card` | `DEBIT`, `CREDIT` | MySQL `card_db` | **Pub:** `card.events.v1`<br>**Sub:** `account.events.v1` | [Portal](card-service/docs/ARCHITECTURE_PORTAL.html) • [API Catalog](card-service/docs/API_CATALOG.md) |

---

## 🔄 Inter-Service Communication Flow

```mermaid
flowchart LR
    Acc["account-service (:8081)<br/>Savings & Current"]
    Loan["loan-service (:8082)<br/>Personal, Home & Car"]
    Card["card-service (:8083)<br/>Debit & Credit"]
    Kafka{{"Apache Kafka<br/>account.events.v1<br/>loan.events.v1<br/>card.events.v1"}}

    Loan -->|"Sync RestClient: GET /api/v1/accounts/{acc}/validation"| Acc
    Card -->|"Sync RestClient: GET /api/v1/accounts/{acc}/validation"| Acc
    Acc -->|"ACCOUNT_CREATED / KYC_UPDATED / ACCOUNT_STATUS_CHANGED"| Kafka
    Kafka -->|"Auto-flag Loans & Auto-freeze Debit Cards on DORMANT"| Loan
    Kafka -->|"Auto-freeze Debit Cards on DORMANT"| Card
    Loan -->|"LOAN_DISBURSED / EMI_PAID"| Kafka
    Card -->|"CARD_TXN_AUTHORIZED"| Kafka
    Kafka -->|"Credit Loan Disbursement / Debit Card Spend / Refresh Activity"| Acc
```

---

## 🚀 Independent Build & Verification (Per Service)

Each directory is a standalone Maven project with its own `pom.xml`, 5 YAML profiles (`application.yaml`, `dev`, `uat`, `prod`, `test`), `docker-compose.yml`, `k8s/`, `gcloud/`, `scripts/`, and `docs/`:

```powershell
# Test each service independently (H2 MODE=MySQL, Kafka listener auto-startup disabled)
mvn -f account-service/pom.xml clean test
mvn -f loan-service/pom.xml clean test
mvn -f card-service/pom.xml clean test

# Run locally on Windows (Jib skipped)
$env:JIB_SKIP = "true"
mvn -f account-service/pom.xml spring-boot:run -Dspring-boot.run.profiles=dev
mvn -f loan-service/pom.xml spring-boot:run -Dspring-boot.run.profiles=dev
mvn -f card-service/pom.xml spring-boot:run -Dspring-boot.run.profiles=dev
```

Interactive Scalar API UIs:
- `http://localhost:8081/scalar` (`account-service`)
- `http://localhost:8082/scalar` (`loan-service`)
- `http://localhost:8083/scalar` (`card-service`)

---

## 🐳 Run Entire Ecosystem Together via Docker Compose

1. Build local Jib container images for all 3 independent services:
   ```powershell
   $env:JIB_SKIP = "false"
   $env:DOCKER_USERNAME = "amsidh"
   mvn -f account-service/pom.xml clean package -Pdocker-local
   mvn -f loan-service/pom.xml clean package -Pdocker-local
   mvn -f card-service/pom.xml clean package -Pdocker-local
   ```
2. Start MySQL 8 (isolated DBs `account_db`, `loan_db`, `card_db`), Apache Kafka, and all 3 services:
   ```powershell
   docker compose up -d
   docker compose ps
   ```
