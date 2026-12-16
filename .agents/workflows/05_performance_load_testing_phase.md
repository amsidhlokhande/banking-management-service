# 📋 Phase 5 Execution Workflow: Universal Performance & SLA Certification

## 1. Objective
**Master Orchestrator 2** directs **Slave S8 (`slaves/S8_PERFORMANCE_K6_SRE_AGENT.md`)** in Wave 4 to execute dynamic Grafana k6 load tests with W3C `traceparent` + `X-Correlation-Id`, validate OTel end-to-end tracing under load, and certify SLAs.

---

## 2. Step-by-Step Performance Testing Sequence

### Step 5.1: Configure Parameterized k6 Harness
1. Verify k6 is installed (`k6 version`).
2. Configure [`.agents/templates/k6-load-test.js`](../templates/k6-load-test.js) (or generate a custom `scripts/k6-{service}-load-test.js`) via `--env` flags using URL grouping `name` tags:
   - `BASE_URL` (e.g., `http://localhost:8080`)
   - `READ_PATH` (e.g., `/api/v1/{resource}/{randId}` or `/actuator/health`)
   - `WRITE_PATH` & `WRITE_PAYLOAD` (optional mutation endpoint with `{randId}` / `{randQty}`)
   - `TARGET_RPS`, `P95_MS`, `P99_MS`, `AUTH_TOKEN`

### Step 5.2: Execute Warmup, Load & Burst Stages
- Execute a short read + write JIT/Hikari warmup before timed measurement.
- For **Kubernetes** targets, execute `grafana/k6` **in-cluster** against `ClusterIP` service DNS (do NOT run high-RPS suites through Windows `kubectl port-forward`).
```powershell
k6 run `
  --env BASE_URL=http://localhost:8080 `
  --env READ_PATH=/api/v1/{resource}/{randId} `
  --env WRITE_PATH=/api/v1/{resource} `
  --env WRITE_PAYLOAD='{"customerId":"CUST-{randId}","quantity":{randQty}}' `
  --env TARGET_RPS=250 `
  --out json=load-test-metrics.json `
  .agents/templates/k6-load-test.js
```

### Step 5.3: Hop-by-Hop Latency Analysis
1. Collect trace spans (OpenTelemetry / Zipkin / Jaeger / structured JSON `executionTimeMs` logs) grouped by `X-Correlation-Id`.
2. Measure each hop (`Client ➔ Edge/Auth ➔ App Logic ➔ Cache/DB ➔ Broker ➔ Egress`), inspect pod CPU throttling / HPA replica stability, and flag any hop consuming > 40% of total latency budget.

### Step 5.4: Publish Observed Matrices & Gate 5
1. Query live `status.readyReplicas` and record **only observed measurements** (never fabricated metrics) into `docs/SERVICE_GUIDE.md`, `K6_LOAD_TEST_REPORT.md`, and `docs/ARCHITECTURE_PORTAL.html`.
2. Present **Gate 5** report and ask: `[certify / tune <hop> / re-run <rps>]`.
