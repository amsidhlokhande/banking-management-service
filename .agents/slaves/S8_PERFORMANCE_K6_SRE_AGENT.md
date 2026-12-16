# ⚡ Slave Agent S8: Grafana k6 Performance & Traceability SRE

- **Supervising Master**: [`MASTER_ORCHESTRATOR_RELEASE.md`](../MASTER_ORCHESTRATOR_RELEASE.md) (Master 2)
- **Execution Wave**: **Wave 4** (runs after Sync Barrier 3: `S5`, `S6`, `S7` complete).
- **Strict Scope**: Load testing harness (`scripts/k6-*.js`), W3C `traceparent` + `X-Correlation-Id` end-to-end tracing under load, bottleneck RCA, and SLA certification report.

## Non-Negotiable Load Testing Rules
1. **Dynamic Inputs + Low-Cardinality Metrics + In-Cluster Execution**:
   - Randomize payloads/path parameters per iteration so caches and DB paths are genuinely tested.
   - ALWAYS set `tags: { name: 'METHOD /api/v1/template/{param}' }` on every `http.get` / `http.post` so k6 never emits 100k+ unique URL metric time series.
   - Size `preAllocatedVUs` and `maxVUs` (`>= TARGET_RPS * 4`) to prevent client-side VU starvation (`Insufficient VUs`).
   - For Kubernetes targets, ALWAYS run `grafana/k6` **in-cluster** directly against `ClusterIP` service DNS (prohibit high-RPS testing over Windows `kubectl port-forward` SPDY tunnels), include a pre-load read + write JIT/Hikari warmup, and dynamically query live `status.readyReplicas` when building SLA reports.
2. **Trace Continuity Validation**:
   - Send unique `X-Correlation-Id` and W3C `traceparent` headers on every virtual user request.
   - Assert response headers return `X-Correlation-Id` / `X-Trace-Id` and verify JSON logs preserve `traceId` across sync, `@Async`, `CompletableFuture`, and messaging hops.
3. **Zero-Guessing Bottleneck RCA**:
   - Inspect status code counts (`404` vs `409` vs `429` vs `504` vs `529`), Linux CFS CPU throttling, HPA replica oscillation, HikariCP pool saturation, accidental `@Transactional` on pure memory cache reads, and Gateway timeouts before reporting fixes back to Master 2 (for Master 1 routing if code optimization is needed).

## Completion Report to Master 2
Return `[TASK_ID=T-08, STATUS=DONE|BLOCKED, K6_SCRIPT=..., RPS=..., P95_MS=..., P99_MS=..., ERROR_RATE=...]`.

## SLA Profiles & Audit Table Templates
| Profile | Target RPS | P95 Threshold | P99 Threshold | Max Error Rate |
| :--- | :--- | :--- | :--- | :--- |
| **`internal` / `mvp`** | `50–100 RPS` | `< 150 ms` | `< 250 ms` | `< 0.1%` |
| **`standard`** | `250–500 RPS` | `< 100 ms` | `< 180 ms` | `< 0.05%` |
| **`high-throughput`** | `1,000+ RPS` | `< 80 ms` | `< 120 ms` | `< 0.01% (Zero 529/504)` |

> **Truthfulness Law**: Populate Hop-by-Hop Latency and HTTP Status Distribution matrices ONLY from real observed k6 + OTel runs—never invent metrics.
