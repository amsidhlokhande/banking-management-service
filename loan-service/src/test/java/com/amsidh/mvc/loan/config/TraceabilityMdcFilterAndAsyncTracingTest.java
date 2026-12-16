package com.amsidh.mvc.loan.config;

import com.amsidh.mvc.loan.filter.TraceabilityMdcFilter;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TraceabilityMdcFilterAndAsyncTracingTest.AsyncTraceProbe.class)
class TraceabilityMdcFilterAndAsyncTracingTest {

    @Autowired
    private TraceabilityMdcFilter traceabilityMdcFilter;

    @Autowired
    private Tracer tracer;

    @Autowired
    @Qualifier("tracedAsyncExecutor")
    private Executor tracedAsyncExecutor;

    @Autowired
    @Qualifier("tracedExecutorService")
    private ExecutorService tracedExecutorService;

    @Autowired
    private AsyncTraceProbe asyncTraceProbe;

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void filterShouldPopulateHeadersAndClearMdcAfterExecution() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/loans/LN-1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        String[] observedCorrelationInChain = new String[1];
        FilterChain chain = (req, res) -> observedCorrelationInChain[0] = MDC.get("correlationId");

        traceabilityMdcFilter.doFilter(request, response, chain);

        assertThat(observedCorrelationInChain[0]).isNotBlank();
        assertThat(response.getHeader(TraceabilityMdcFilter.CORRELATION_HEADER))
                .isEqualTo(observedCorrelationInChain[0]);
        assertThat(response.getHeader(TraceabilityMdcFilter.TRACE_HEADER)).isNotBlank();
        assertThat(MDC.get("correlationId")).isNull();
    }

    @Test
    void completableFutureAndAsyncShouldPropagateTraceIdAndCorrelationId() throws Exception {
        Span span = tracer.nextSpan().name("loan-async-test-span").start();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            String expectedTraceId = span.context().traceId();
            MDC.put("correlationId", "corr-async-prop-123");
            MDC.put("traceId", expectedTraceId);

            CompletableFuture<String> cfResult = CompletableFuture.supplyAsync(() -> {
                Span workerSpan = tracer.currentSpan();
                String workerTraceId = workerSpan != null ? workerSpan.context().traceId() : MDC.get("traceId");
                return MDC.get("correlationId") + "|" + workerTraceId;
            }, tracedAsyncExecutor);

            assertThat(cfResult.get()).isEqualTo("corr-async-prop-123|" + expectedTraceId);

            String asyncMethodResult = asyncTraceProbe.captureTraceContext().get();
            assertThat(asyncMethodResult).isEqualTo("corr-async-prop-123|" + expectedTraceId);

            String virtualThreadResult = tracedExecutorService.submit(() -> {
                Span vtSpan = tracer.currentSpan();
                String vtTraceId = vtSpan != null ? vtSpan.context().traceId() : null;
                return MDC.get("correlationId") + "|" + vtTraceId;
            }).get();
            assertThat(virtualThreadResult).isEqualTo("corr-async-prop-123|" + expectedTraceId);
        } finally {
            span.end();
        }
    }

    @Component
    static class AsyncTraceProbe {

        @Autowired
        private Tracer tracer;

        @Async("tracedAsyncExecutor")
        public CompletableFuture<String> captureTraceContext() {
            Span span = tracer.currentSpan();
            String traceId = span != null ? span.context().traceId() : MDC.get("traceId");
            return CompletableFuture.completedFuture(MDC.get("correlationId") + "|" + traceId);
        }
    }
}
