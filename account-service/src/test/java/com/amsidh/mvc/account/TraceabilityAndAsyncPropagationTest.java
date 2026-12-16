package com.amsidh.mvc.account;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TraceabilityAndAsyncPropagationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Tracer tracer;

    @Autowired
    @Qualifier("tracedAsyncExecutor")
    private Executor tracedAsyncExecutor;

    @Autowired
    @Qualifier("tracedExecutorService")
    private ExecutorService tracedExecutorService;

    @Test
    void filterShouldPropagateAndReturnCorrelationAndTraceHeaders() throws Exception {
        mockMvc.perform(get("/actuator/health")
                        .header("X-Correlation-Id", "corr-test-12345"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "corr-test-12345"))
                .andExpect(header().exists("X-Trace-Id"));

        assertThat(MDC.get("correlationId")).isNull();
    }

    @Test
    void filterShouldGenerateCorrelationIdWhenMissing() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(header().exists("X-Trace-Id"));
    }

    @Test
    void completableFutureShouldPropagateTraceIdAndCorrelationIdAcrossThreads() {
        Span span = tracer.nextSpan().name("async-propagation-test").start();
        String expectedTraceId = span.context().traceId();
        String expectedCorrId = "corr-async-999";

        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            MDC.put("correlationId", expectedCorrId);
            MDC.put("traceId", expectedTraceId);

            String[] capturedFromTaskExecutor = CompletableFuture.supplyAsync(() -> new String[]{
                    MDC.get("correlationId"),
                    tracer.currentSpan() != null ? tracer.currentSpan().context().traceId() : null
            }, tracedAsyncExecutor).join();

            assertThat(capturedFromTaskExecutor[0]).isEqualTo(expectedCorrId);
            assertThat(capturedFromTaskExecutor[1]).isEqualTo(expectedTraceId);

            String capturedTraceFromVirtualExecutor = CompletableFuture.supplyAsync(
                    () -> tracer.currentSpan() != null ? tracer.currentSpan().context().traceId() : null,
                    tracedExecutorService
            ).join();
            assertThat(capturedTraceFromVirtualExecutor).isEqualTo(expectedTraceId);
        } finally {
            MDC.clear();
            span.end();
        }
    }
}
