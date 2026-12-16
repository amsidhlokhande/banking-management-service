# 📖 Universal Microservice Grafana k6 Load Testing Guide

## 1. Executive Summary & Objective

This guide defines the **Grafana k6** load testing and distributed traceability verification protocol for **any Java Spring Boot microservice** across **Local Windows**, **Docker Compose**, **Kubernetes**, and **Google Cloud** behind an API Gateway or direct service ingress (`http://localhost:8080`).

1. Exercises read (`GET`) and write (`POST`) endpoints using **dynamic inputs / randomized IDs & quantities** and low-cardinality k6 `name` URL grouping tags.
2. Validates sustained throughput (`100 RPS` baseline to `1,000+ RPS` surge) with `P95 < 80ms`, `P99 < 120ms`, and zero `5xx`/`504`/`529` errors.
3. Propagates `X-Correlation-Id` and W3C `traceparent` headers end-to-end across `Client ➔ Gateway/Filter ➔ Controller ➔ Service (@Async / CompletableFuture) ➔ Repository / Cache / Broker`.

---

## 2. Architecture Flow

```mermaid
graph TD
    subgraph K6Engine["Grafana k6 Engine (Go Runtime)"]
        Inputs["Dynamic Path Params & JSON Payloads"]
        ArrivalRate["ramping-arrival-rate Executor"]
        Thresholds["Thresholds (P95, P99, 0% 5xx/529)"]
    end

    subgraph TargetApp["Target Java Spring Boot Microservice"]
        Filter["TraceabilityMdcFilter<br/>(X-Correlation-Id + traceId + executionTimeMs)"]
        Controller["REST Controller (/api/v1/...)"]
        Service["Service Layer (Sync / @Async / CompletableFuture)"]
        Data["Primary DB (MySQL/Postgres) / Redis Cache / Kafka"]
    end

    subgraph Tracing["Observability"]
        Logs["JSON Logs (logback-spring.xml + PII Masking)"]
        Otel["Micrometer + OpenTelemetry / Prometheus"]
    end

    K6Engine -->|"GET/POST + X-Correlation-Id + traceparent"| Filter
    Filter --> Controller --> Service --> Data
    Service -.->|Trace Spans| Otel
    Filter -.->|Structured JSON| Logs
```

---

## 3. Step-by-Step Load Testing Protocol

### Step 1: Verify Service Health & Smoke Endpoint
```powershell
# 1. Verify Kubernetes pods (if running in Docker Desktop K8s / GKE)
kubectl get pods -A

# 2. Verify Spring Boot Actuator readiness probe
Invoke-RestMethod -Uri "http://localhost:8080/actuator/health" -Method Get
```

### Step 2: Install or Run Grafana k6
- **Windows (Native CLI)**:
  ```powershell
  winget install k6 --source winget
  ```
- **Or Docker Container (No local install needed)**:
  Use `http://host.docker.internal:8080` so the Docker container reaches your Windows localhost/Kubernetes ingress:
  ```powershell
  docker pull grafana/k6:latest
  ```

### Step 3: Run Dynamic Parameterized k6 Test ([`.agents/templates/k6-load-test.js`](../templates/k6-load-test.js))

`k6-load-test.js` supports `{randId}` and `{randQty}` placeholders so every virtual user iteration sends unique dynamic inputs while keeping k6 metric tags grouped via `tags.name`:

```powershell
# A. Dynamic Read + Write Load Test on Windows
k6 run `
  --env BASE_URL=http://localhost:8080 `
  --env READ_PATH=/api/v1/{resource}/{randId} `
  --env WRITE_PATH=/api/v1/{resource} `
  --env WRITE_PAYLOAD='{"customerId":"CUST-{randId}","quantity":{randQty}}' `
  --env TARGET_RPS=250 `
  --env P95_MS=80 `
  --env P99_MS=120 `
  --out json=load-test-metrics.json `
  .agents/templates/k6-load-test.js
```

```powershell
# B. Same Test via Docker grafana/k6 Against Local / Docker Desktop Kubernetes
docker run --rm -i `
  -v "${PWD}/.agents/templates:/templates" `
  grafana/k6 run `
  --env BASE_URL=http://host.docker.internal:8080 `
  --env READ_PATH=/api/v1/{resource}/{randId} `
  --env WRITE_PATH=/api/v1/{resource} `
  --env WRITE_PAYLOAD='{"customerId":"CUST-{randId}","quantity":{randQty}}' `
  --env TARGET_RPS=250 `
  /templates/k6-load-test.js
```

> **Service-Specific Harness Rule**: When **Slave S8** generates a custom k6 script for a specific service (`scripts/k6-{service}-load-test.js`), rotate all seeded lookup sets (`PAIRS` / `IDS`), run a short read + `POST` warmup before measurement, and always set `tags: { name: 'METHOD /api/v1/template/{param}' }` to prevent high-cardinality time-series warnings.

```powershell
# C. In-Cluster Kubernetes Execution (Required for K8s Targets — avoid port-forward throttling)
kubectl run k6-runner -n <namespace> --rm -i --restart=Never --image=grafana/k6:latest -- `
  run --env BASE_URL=http://<service>.<namespace>.svc.cluster.local:<port> - < scripts/k6-<service>-load-test.js
```

---

## 4. Hop-by-Hop Remediation Playbook

1. **High P95 / HTTP `504` Gateway Timeout on Read Endpoints**: Ensure pure in-memory/Redis cache read methods are **NOT** annotated with `@Transactional(readOnly = true)` (which forces unnecessary HikariCP JDBC checkouts per request).
2. **Database / Outbox Slow (`> 50%` of P99)**: Tune HikariCP pool sizing (`maximum-pool-size`, `minimum-idle`), inspect slow queries (`EXPLAIN`), and add composite indexes on filter/join keys.
3. **Async / `CompletableFuture` Losing `traceId`**: Ensure all background tasks execute on `tracedAsyncExecutor` (`ContextPropagatingTaskDecorator`) or `tracedExecutorService` (`ContextExecutorService.wrap`), never bare `ForkJoinPool.commonPool()`.
4. **High k6 Time-Series Warning (`> 100k` series)**: Set `tags: { name: '...' }` on `http.get` / `http.post` instead of letting randomized query/path variables become distinct metric series names.
5. **HTTP `429` / `529` / Latency Under Peak Bursts**: Run Kubernetes k6 suites in-cluster against `ClusterIP` DNS (not Windows `port-forward`), verify CPU `limits` avoid `1000m` CFS throttling, inspect live `readyReplicas` / HPA stability, and enable Caffeine short-TTL read caching or async ingress queuing (`202 Accepted`).
