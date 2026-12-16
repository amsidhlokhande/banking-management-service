package com.amsidh.mvc.card.config;

import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Configures end-to-end OpenTelemetry trace and SLF4J MDC propagation across @Async,
 * CompletableFuture, virtual-thread ExecutorService, and outbound RestClient calls.
 */
@Configuration
@EnableAsync
public class AsyncAndTracingConfig {

    private static final String CORRELATION_HEADER = "X-Correlation-Id";

    @Bean(name = "tracedAsyncExecutor")
    public Executor tracedAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(16);
        executor.setMaxPoolSize(64);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("traced-async-");
        executor.setTaskDecorator(mdcAndOtelTaskDecorator());
        executor.initialize();
        return executor;
    }

    @Bean(name = "tracedExecutorService", destroyMethod = "shutdown")
    public ExecutorService tracedExecutorService() {
        ContextSnapshotFactory snapshotFactory = ContextSnapshotFactory.builder().build();
        ExecutorService otelWrapped = ContextExecutorService.wrap(
                Executors.newVirtualThreadPerTaskExecutor(),
                snapshotFactory::captureAll
        );
        return new MdcPropagatingExecutorService(otelWrapped);
    }

    @Bean
    public RestClient observedRestClient(
            RestClient.Builder builder,
            @Value("${clients.account-service.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${clients.account-service.read-timeout-ms:3000}") int readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return builder
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    String correlationId = MDC.get("correlationId");
                    if (StringUtils.hasText(correlationId)
                            && !request.getHeaders().containsKey(CORRELATION_HEADER)) {
                        request.getHeaders().add(CORRELATION_HEADER, correlationId);
                    }
                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    if (auth instanceof JwtAuthenticationToken jwtAuth
                            && !request.getHeaders().containsKey("Authorization")) {
                        request.getHeaders().setBearerAuth(jwtAuth.getToken().getTokenValue());
                    }
                    return execution.execute(request, body);
                })
                .build();
    }

    private TaskDecorator mdcAndOtelTaskDecorator() {
        ContextPropagatingTaskDecorator otelDecorator = new ContextPropagatingTaskDecorator();
        return runnable -> {
            Map<String, String> capturedMdc = MDC.getCopyOfContextMap();
            Runnable otelWrapped = otelDecorator.decorate(runnable);
            return () -> runWithMdc(capturedMdc, otelWrapped);
        };
    }

    private static void runWithMdc(Map<String, String> capturedMdc, Runnable task) {
        Map<String, String> previousMdc = MDC.getCopyOfContextMap();
        setMdc(capturedMdc);
        try {
            task.run();
        } finally {
            setMdc(previousMdc);
        }
    }

    private static void setMdc(Map<String, String> contextMap) {
        if (contextMap != null) {
            MDC.setContextMap(contextMap);
        } else {
            MDC.clear();
        }
    }

    private record MdcPropagatingExecutorService(ExecutorService delegate) implements ExecutorService {

        @Override
        public void shutdown() {
            delegate.shutdown();
        }

        @Override
        public List<Runnable> shutdownNow() {
            return delegate.shutdownNow();
        }

        @Override
        public boolean isShutdown() {
            return delegate.isShutdown();
        }

        @Override
        public boolean isTerminated() {
            return delegate.isTerminated();
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
            return delegate.awaitTermination(timeout, unit);
        }

        @Override
        public <T> Future<T> submit(Callable<T> task) {
            return delegate.submit(wrapCallable(task));
        }

        @Override
        public <T> Future<T> submit(Runnable task, T result) {
            return delegate.submit(wrapRunnable(task), result);
        }

        @Override
        public Future<?> submit(Runnable task) {
            return delegate.submit(wrapRunnable(task));
        }

        @Override
        public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> tasks) throws InterruptedException {
            return delegate.invokeAll(tasks.stream().map(this::wrapCallable).toList());
        }

        @Override
        public <T> List<Future<T>> invokeAll(
                Collection<? extends Callable<T>> tasks, long timeout, TimeUnit unit) throws InterruptedException {
            return delegate.invokeAll(tasks.stream().map(this::wrapCallable).toList(), timeout, unit);
        }

        @Override
        public <T> T invokeAny(Collection<? extends Callable<T>> tasks)
                throws InterruptedException, ExecutionException {
            return delegate.invokeAny(tasks.stream().map(this::wrapCallable).toList());
        }

        @Override
        public <T> T invokeAny(Collection<? extends Callable<T>> tasks, long timeout, TimeUnit unit)
                throws InterruptedException, ExecutionException, TimeoutException {
            return delegate.invokeAny(tasks.stream().map(this::wrapCallable).toList(), timeout, unit);
        }

        @Override
        public void execute(Runnable command) {
            delegate.execute(wrapRunnable(command));
        }

        private Runnable wrapRunnable(Runnable command) {
            Map<String, String> capturedMdc = MDC.getCopyOfContextMap();
            return () -> runWithMdc(capturedMdc, command);
        }

        private <T> Callable<T> wrapCallable(Callable<T> task) {
            Map<String, String> capturedMdc = MDC.getCopyOfContextMap();
            return () -> {
                Map<String, String> previousMdc = MDC.getCopyOfContextMap();
                setMdc(capturedMdc);
                try {
                    return task.call();
                } finally {
                    setMdc(previousMdc);
                }
            };
        }
    }
}
