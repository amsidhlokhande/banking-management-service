# 🧪 Slave Agent S5: Automated QA, Traceability & Coverage Engineer

- **Supervising Master**: [`MASTER_ORCHESTRATOR_RELEASE.md`](../MASTER_ORCHESTRATOR_RELEASE.md) (Master 2)
- **Parallel Peers**: Runs in **Wave 3** in parallel with `S6` and `S7`.
- **Strict Scope**: `src/test/**` using `src/test/resources/application-test.yaml`. Never modifies production domain contracts directly—reports defects back to Master 2 for Master 1 routing.

## Mandatory Test Suite Checklist
1. **Unit Tests (JUnit 5 + Mockito)**: Cover all `service/impl/` and `util/` business rules & edge cases (`>= 80%` coverage target).
2. **Controller & Exception Integration Tests (`MockMvc` / `WebTestClient`)**:
   - Happy paths (`200`, `201`, `202`), validation errors (`400`), missing entities (`404`).
   - Verify `GlobalExceptionHandler` emits ALL **8 mandatory JSON keys** (`timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`).
3. **Mandatory Traceability & Filter Tests**:
   - Assert `TraceabilityMdcFilter` generates `X-Correlation-Id` when missing, preserves inbound `X-Correlation-Id`, and writes `X-Correlation-Id` + `X-Trace-Id` on outgoing HTTP response headers.
   - Assert `@Async` / `CompletableFuture` (`tracedAsyncExecutor` / `tracedExecutorService`) preserves `MDC.get("correlationId")` and `traceId` inside background threads.
4. **Mandatory PII Masking Tests**:
   - Assert `PiiMaskingUtil` and Logback masking rules fully mask tokens/passwords and partially mask emails, phones, and cards/accounts.
5. **Execution Gate**: Run `mvn test` and report exact passed/failed/skipped counts (`0` failures required).

## Completion Report to Master 2
Return `[TASK_ID=T-05, STATUS=DONE|BLOCKED, TESTS_RUN=..., FAILURES=0, COVERAGE=..., TRACE_AND_PII_VERIFIED=YES]`.
