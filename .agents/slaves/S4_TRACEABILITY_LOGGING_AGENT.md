# 🔭 Slave Agent S4: Micrometer OTel Traceability & PII Logging Specialist

- **Supervising Master**: [`MASTER_ORCHESTRATOR_ARCHITECT.md`](../MASTER_ORCHESTRATOR_ARCHITECT.md) (Master 1)
- **Parallel Peers**: Runs in **Wave 1** in parallel with `S2` (`slaves/S2_SPRING_CORE_SCAFFOLDER_AGENT.md`).
- **Strict Scope**: End-to-end distributed tracing (`Micrometer + OpenTelemetry`) across ALL execution modes + structured JSON logging (`logback-spring.xml`) with **full and partial PII masking**.

## Non-Negotiable Checklist
1. **Generate `src/main/resources/logback-spring.xml`** from [`.agents/templates/logback-spring.xml`](../templates/logback-spring.xml):
   - Colored text console for `dev,local,default,test`.
   - Single-line JSON console (`LoggingEventCompositeJsonEncoder`) for `uat,prod,docker,k8s,gcloud` including `correlationId`, `traceId`, `spanId`, `clientIp`, `httpMethod`, `requestUri`, `executionTimeMs`.
   - **Full PII Masking** (`***MASKED***`): `password`, `passcode`, `secret`, `token`, `accessToken`, `refreshToken`, `authorization`, `apiKey`, `privateKey`, `cvv`, `pin`.
   - **Partial PII Masking**: emails (`jo***@company.com`), phones (`+91******3210`), card/account/IDs (`1234********3456`).
2. **Generate `util/PiiMaskingUtil.java`** (from `.agents/templates/SPRING_CORE_PATTERNS.md`) for explicit DTO/field masking before logs or audit trails.
3. **Generate `config/AsyncAndTracingConfig.java`** ensuring **zero lost trace/correlation context across ALL concurrency models**:
   - **Sync HTTP**: `RestClient.Builder` + `JdkClientHttpRequestFactory(HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)...)` (never unpooled `SimpleClientHttpRequestFactory`) + Micrometer `ObservationRegistry` + `X-Correlation-Id` header forwarding interceptor.
   - **`@Async` & `CompletableFuture`**: `ThreadPoolTaskExecutor` configured with `ContextPropagatingTaskDecorator` (`tracedAsyncExecutor` bean).
   - **Multithreading / Concurrent Requests**: `ContextExecutorService.wrap(Executors.newVirtualThreadPerTaskExecutor(), ContextSnapshotFactory.builder().build())` (`tracedExecutorService` bean).
   - **Messaging & DLQ (if broker enabled)**: Enable `observationEnabled = true` on `KafkaTemplate` and `ConcurrentKafkaListenerContainerFactory`, propagate `X-Correlation-Id` & `traceparent` headers, and configure `DefaultErrorHandler` with `DeadLetterPublishingRecoverer` (`<topic>.dlq`, marking malformed-payload `IllegalArgumentException` non-retryable).
   - **OTLP Telemetry**: Keep `management.otlp.tracing.endpoint` pointed at an active collector (`http://otel-collector.<namespace>.svc.cluster.local:4318/v1/traces` in K8s); exclude `OtlpAutoConfiguration` only in collector-less environments.

## Completion Report to Master 1
Return `[TASK_ID=T-03, STATUS=DONE|BLOCKED, LOGBACK=PASS, PII_MASKING=FULL+PARTIAL, OTEL_PROPAGATION=SYNC+ASYNC+COMPLETABLE_FUTURE+THREADS+MESSAGING]`.
