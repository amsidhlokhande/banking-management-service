# 🚢 Standardized Deployment Templates (Windows, Docker Compose, Kubernetes, GCloud)

Used by **Slave S7 (`S7_JIB_DEVOPS_CLOUD_AGENT.md`)** and **Slave S6 (`S6_VISUAL_DOCS_AGENT.md`)** across all **100+ microservices**.

---

## 1. `.env.example` (Never Commit Real Secrets)
```dotenv
SERVICE_NAME={{SERVICE_NAME}}
SERVER_PORT=8080
SPRING_PROFILES_ACTIVE=dev

# Database & Cache
DB_URL=jdbc:mysql://localhost:3306/{{DB_NAME}}?useSSL=false&allowPublicKeyRetrieval=true
DB_USERNAME=root
DB_PASSWORD=changeme

# OpenTelemetry / Tracing
OTEL_TRACING_PROBABILITY=1.0
OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318/v1/traces

# Google Jib & Docker Hub Credentials (Toggle JIB_SKIP=true to disable Jib)
DOCKER_USERNAME=your-dockerhub-username
DOCKER_PASSWORD=your-dockerhub-token
JIB_SKIP=false
```

---

## 2. Local Windows PowerShell Scripts (`scripts/`)

### `scripts/build-jib.ps1`
```powershell
param(
    [ValidateSet("local", "push")]
    [string]$Mode = "local",
    [switch]$SkipJib
)

$env:JIB_SKIP = if ($SkipJib) { "true" } else { "false" }

if ($Mode -eq "push") {
    if (-not $env:DOCKER_USERNAME -or -not $env:DOCKER_PASSWORD) {
        Write-Error "Set DOCKER_USERNAME and DOCKER_PASSWORD environment variables before pushing."
        exit 1
    }
    mvn clean package -Pdocker-push
} else {
    mvn clean package -Pdocker-local
}
```

### `scripts/run-local.ps1`
```powershell
$env:JIB_SKIP = "true"
$env:SPRING_PROFILES_ACTIVE = "dev"
mvn spring-boot:run
```

---

## 3. `docker-compose.yml` Baseline
```yaml
services:
  mysql:
    image: mysql:8.0
    environment:
      MYSQL_DATABASE: ${DB_NAME:-appdb}
      MYSQL_ROOT_PASSWORD: ${DB_PASSWORD:-root}
    ports:
      - "3306:3306"
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      interval: 10s
      timeout: 5s
      retries: 5

  service:
    image: ${DOCKER_USERNAME}/{{SERVICE_NAME}}:latest
    ports:
      - "${SERVER_PORT:-8080}:${SERVER_PORT:-8080}"
    environment:
      SPRING_PROFILES_ACTIVE: prod
      DB_URL: jdbc:mysql://mysql:3306/${DB_NAME:-appdb}?useSSL=false&allowPublicKeyRetrieval=true
      DB_USERNAME: root
      DB_PASSWORD: ${DB_PASSWORD:-root}
    depends_on:
      mysql:
        condition: service_healthy
    healthcheck:
      test: ["CMD-SHELL", "wget -qO- http://localhost:${SERVER_PORT:-8080}/actuator/health/readiness || exit 1"]
      interval: 10s
      timeout: 5s
      retries: 6
```

---

## 4. Kubernetes Manifest Baseline (`k8s/deployment.yaml`, `StatefulSet`, & `OTel Collector`)
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: {{SERVICE_NAME}}
spec:
  replicas: 2
  selector:
    matchLabels:
      app: {{SERVICE_NAME}}
  template:
    metadata:
      labels:
        app: {{SERVICE_NAME}}
    spec:
      securityContext:
        runAsNonRoot: true
        runAsUser: 1000
        runAsGroup: 1000
        fsGroup: 1000
      containers:
        - name: {{SERVICE_NAME}}
          image: {{DOCKER_USERNAME}}/{{SERVICE_NAME}}:latest
          imagePullPolicy: IfNotPresent
          securityContext:
            allowPrivilegeEscalation: false
            capabilities:
              drop: ["ALL"]
          resources:
            requests:
              cpu: "500m"
              memory: "512Mi"
            limits:
              # Avoid 1000m CFS CPU throttling during JIT warmup / concurrent bursts
              cpu: "3000m"
              memory: "1024Mi"
          ports:
            - containerPort: 8080
          env:
            - name: SPRING_PROFILES_ACTIVE
              value: "k8s"
            - name: SPRING_JPA_HIBERNATE_DDL_AUTO
              value: "validate"
            - name: OTEL_EXPORTER_OTLP_ENDPOINT
              value: "http://otel-collector:4318/v1/traces"
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            initialDelaySeconds: 20
            periodSeconds: 5
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
            initialDelaySeconds: 30
            periodSeconds: 10
```

### Stateful Infrastructure (`StatefulSet` + PVC + `Secret`-Backed Init) & OTel Collector
- Always run MySQL and Kafka as `StatefulSet`s with `volumeClaimTemplates` (`5Gi`, never ephemeral `emptyDir`), `startupProbe`, and `Secret`-mounted credentials (`MYSQL_ROOT_PASSWORD` via `secretKeyRef`, never plaintext init SQL).
- Tune MySQL flags (`--max-connections=400`, `--innodb-buffer-pool-size=512M`, `--innodb-io-capacity=1000`, `--skip-log-bin` in non-replicated single-instance setups) so connection pool bursts match Hikari limits (`max_connections >= sum(HIKARI_MAX_POOL)`).
- Deploy an in-cluster `otel/opentelemetry-collector` service exposing `:4317` (gRPC), `:4318` (HTTP OTLP), and `:13133` health check.

---

## 5. Google Cloud Deployment Script (`gcloud/deploy-cloudrun.ps1`)
```powershell
param(
    [string]$ProjectId = $env:GCP_PROJECT_ID,
    [string]$Region = "asia-south1",
    [string]$Image = "docker.io/$($env:DOCKER_USERNAME)/{{SERVICE_NAME}}:latest"
)

if (-not $ProjectId) {
    Write-Error "Set GCP_PROJECT_ID or pass -ProjectId."
    exit 1
}

gcloud config set project $ProjectId
gcloud run deploy {{SERVICE_NAME}} `
  --image $Image `
  --region $Region `
  --platform managed `
  --port 8080 `
  --set-env-vars "SPRING_PROFILES_ACTIVE=gcloud" `
  --allow-unauthenticated
```
