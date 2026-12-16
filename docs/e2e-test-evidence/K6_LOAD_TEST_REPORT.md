# Grafana k6 Kubernetes Load Test & SLA Certification Report

- **Executed At (UTC)**: `2026-12-16T06:12:30Z`
- **Target**: In-Cluster Kubernetes Services (`banking-platform` namespace, `ClusterIP` load-balancing across `account-service=3`, `loan-service=3`, `card-service=3` ready replicas)
- **Load Profile**: `ramping-arrival-rate` -> `100 RPS` sustained (`120 RPS` burst) across 50s per service, rotating across 40 seeded records
- **SLA Thresholds**: `P95 < 150 ms` | `P99 < 250 ms` | `Error Rate < 0.1%` | `Zero HTTP 529`

## 1. Observed k6 Results Summary

| Service | Total Reqs | Achieved RPS | Avg (ms) | Med (ms) | P90 (ms) | P95 (ms) | P99 (ms) | Max (ms) | Fail Rate | Thresholds |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| `account-service` | 4324 | 86.48 | 11.75 | 7.22 | 27.98 | 33.34 | 59.93 | 296.95 | 0% | **PASS** |
| `loan-service` | 4324 | 86.48 | 17.12 | 5.72 | 26.78 | 36.82 | 232.32 | 1629.34 | 0% | **PASS** |
| `card-service` | 4324 | 86.48 | 12.00 | 6.67 | 29.14 | 34.94 | 53.98 | 223.19 | 0% | **PASS** |

## 2. Evidence Artifacts
- [k6-account-service-summary.json](k6-account-service-summary.json) / [k6-account-service-output.txt](k6-account-service-output.txt)
- [k6-loan-service-summary.json](k6-loan-service-summary.json) / [k6-loan-service-output.txt](k6-loan-service-output.txt)
- [k6-card-service-summary.json](k6-card-service-summary.json) / [k6-card-service-output.txt](k6-card-service-output.txt)
- [k6-pod-trace-sample.txt](k6-pod-trace-sample.txt)
