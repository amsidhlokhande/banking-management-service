# 📋 Phase 4 Execution Workflow: Universal DevOps & Cloud Automation

## 1. Objective
**Master Orchestrator 2** directs **Slave S7 (`slaves/S7_JIB_DEVOPS_CLOUD_AGENT.md`)** in parallel during Wave 3 to configure Google **Jib Maven Plugin** (`DOCKER_USERNAME`, `DOCKER_PASSWORD`, `JIB_SKIP` toggle) plus **Local Windows**, **Docker Compose**, **Kubernetes**, and **Google Cloud (`gcloud`)** automation.

---

## 2. Step-by-Step DevOps Sequence

### Step 4.1: Local Workstation Runners (Windows & Unix)
1. Create `.env.example` and local runner scripts (`scripts/run-local.ps1` and/or `scripts/run-local.sh` + `stop-local.ps1`).
2. Boot required backing containers (DB, Redis, Kafka/RabbitMQ) and start the app using the stack's native command (`mvn`/`java -jar`, `uvicorn`, `gunicorn`, `pnpm start`, `go run`).

### Step 4.2: Google Jib Containerization (`DOCKER_USERNAME`, `DOCKER_PASSWORD`, `JIB_SKIP`)
1. Configure `jib-maven-plugin` in `pom.xml` with a digest-pinned base image (`@sha256:...`), non-root `<user>1000:1000</user>`, Docker Hub credentials from `${env.DOCKER_USERNAME}` / `${env.DOCKER_PASSWORD}`, and toggleable via `JIB_SKIP=true` or `-Djib.skip=true`.
2. Add Windows helper `scripts/build-jib.ps1` supporting `-Pdocker-local` and `-Pdocker-push`.

### Step 4.3: Docker Compose, Kubernetes & Google Cloud (`gcloud/`)
1. **Docker Compose**: Define service(s) + backing DB/Redis/Kafka/OTel with `healthcheck` and `depends_on: condition: service_healthy`.
2. **Kubernetes (`k8s/` & `k8s-infra/`)**: Deploy MySQL/Kafka via `StatefulSet` + PVCs + `startupProbe` + `Secret`-backed DB init; deploy an in-cluster OTel Collector (`:4318`); deploy microservices with ConfigMap (`ddl-auto: validate`), Secret, Deployment with `securityContext` (`runAsUser: 1000`) & non-throttled CPU limits, `/actuator/health/liveness` & `/readiness` probes, Service, and cluster-sized HPA.
3. **Google Cloud (`gcloud/`)**: `gcloud/deploy-cloudrun.ps1` / GKE manifests with Cloud SQL & Secret Manager env wiring.

### Step 4.4: CI/CD, Kubernetes & Helm (When Selected in Charter)
1. Create `.github/workflows/ci.yml` running lint, unit/integration tests (`>= 80%`), and Docker build check.
2. When `k8s` or `helm` is selected: generate `k8s/` manifests (Namespace, ConfigMap, Secret, Deployment with `/health/live` & `/health/ready` probes, Service, HPA) and optional `helm/` chart.

### Step 4.5: Interactive Gate 4
Present **Gate 4** summary and ask the user:
1. Run local/container smoke check? (`yes` / `no`)
2. Run k6 Load Test Certification? (`100rps` / `1000rps` / `skip`)
