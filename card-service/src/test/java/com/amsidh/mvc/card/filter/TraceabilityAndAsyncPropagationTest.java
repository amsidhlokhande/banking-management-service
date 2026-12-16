package com.amsidh.mvc.card.filter;

import com.amsidh.mvc.card.config.AsyncAndTracingConfig;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TraceabilityAndAsyncPropagationTest {

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void traceabilityMdcFilter_populatesAndClearsMdcAndSetsResponseHeaders() throws Exception {
        Tracer tracer = mock(Tracer.class);
        Span span = mock(Span.class);
        TraceContext traceContext = mock(TraceContext.class);
        when(traceContext.traceId()).thenReturn("trace-123456");
        when(traceContext.spanId()).thenReturn("span-654321");
        when(span.context()).thenReturn(traceContext);
        when(tracer.currentSpan()).thenReturn(span);

        TraceabilityMdcFilter filter = new TraceabilityMdcFilter(tracer);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/cards/1");
        request.addHeader("X-Correlation-Id", "corr-xyz-999");
        MockHttpServletResponse response = new MockHttpServletResponse();

        AtomicReference<String> insideCorr = new AtomicReference<>();
        AtomicReference<String> insideTrace = new AtomicReference<>();
        FilterChain chain = (req, res) -> {
            insideCorr.set(MDC.get("correlationId"));
            insideTrace.set(MDC.get("traceId"));
        };

        filter.doFilter(request, response, chain);

        assertThat(insideCorr.get()).isEqualTo("corr-xyz-999");
        assertThat(insideTrace.get()).isEqualTo("trace-123456");
        assertThat(response.getHeader("X-Correlation-Id")).isEqualTo("corr-xyz-999");
        assertThat(response.getHeader("X-Trace-Id")).isEqualTo("trace-123456");
        assertThat(MDC.get("correlationId")).isNull();
        assertThat(MDC.get("traceId")).isNull();
    }

    @Test
    void tracedAsyncExecutor_propagatesCorrelationIdAndTraceIdAcrossCompletableFuture() {
        AsyncAndTracingConfig config = new AsyncAndTracingConfig();
        Executor executor = config.tracedAsyncExecutor();

        MDC.put("correlationId", "corr-async-001");
        MDC.put("traceId", "trace-async-001");
        MDC.put("spanId", "span-async-001");

        String result = CompletableFuture.supplyAsync(
                () -> MDC.get("correlationId") + "|" + MDC.get("traceId") + "|" + MDC.get("spanId"),
                executor
        ).join();

        assertThat(result).isEqualTo("corr-async-001|trace-async-001|span-async-001");
    }

    @Test
    void tracedExecutorService_propagatesMdcOnVirtualThreads() throws Exception {
        AsyncAndTracingConfig config = new AsyncAndTracingConfig();
        try (ExecutorService executorService = config.tracedExecutorService()) {
            MDC.put("correlationId", "corr-vt-777");
            MDC.put("traceId", "trace-vt-777");

            String captured = executorService.submit(
                    () -> MDC.get("correlationId") + "|" + MDC.get("traceId")
            ).get();

            assertThat(captured).isEqualTo("corr-vt-777|trace-vt-777");
        }
    }
}
