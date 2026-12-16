package com.amsidh.mvc.loan.config;

import com.amsidh.mvc.loan.filter.TraceabilityMdcFilter;
import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ContextSnapshotFactory;
import io.micrometer.context.ThreadLocalAccessor;
import io.opentelemetry.context.Context;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestInterceptor;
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
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Configures Micrometer/OTel context propagation across @Async, CompletableFuture,
 * virtual-thread executors, and outbound RestClient calls.
 */
@Configuration
@EnableAsync
public class AsyncAndTracingConfig {

    @Bean
    public ContextSnapshotFactory contextSnapshotFactory() {
        ContextRegistry registry = new ContextRegistry();
        registry.registerThreadLocalAccessor(new OtelContextThreadLocalAccessor());
        registry.registerThreadLocalAccessor(new MdcThreadLocalAccessor());
        return ContextSnapshotFactory.builder()
                .contextRegistry(registry)
                .build();
    }

    @Bean(name = "tracedAsyncExecutor")
    public Executor tracedAsyncExecutor(ContextSnapshotFactory contextSnapshotFactory) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(16);
        executor.setMaxPoolSize(64);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("traced-async-");
        executor.setTaskDecorator(new ContextPropagatingTaskDecorator(contextSnapshotFactory));
        executor.initialize();
        return executor;
    }

    @Bean(name = "tracedExecutorService", destroyMethod = "shutdown")
    public ExecutorService tracedExecutorService(ContextSnapshotFactory contextSnapshotFactory) {
        return ContextExecutorService.wrap(
                Executors.newVirtualThreadPerTaskExecutor(),
                contextSnapshotFactory::captureAll
        );
    }

    @Bean
    public RestClient accountServiceRestClient(
            RestClient.Builder builder,
            @Value("${clients.account-service.base-url}") String baseUrl,
            @Value("${clients.account-service.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${clients.account-service.read-timeout-ms:3000}") long readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(correlationIdInterceptor())
                .build();
    }

    private ClientHttpRequestInterceptor correlationIdInterceptor() {
        return (request, body, execution) -> {
            String correlationId = MDC.get("correlationId");
            if (StringUtils.hasText(correlationId)
                    && !request.getHeaders().containsKey(TraceabilityMdcFilter.CORRELATION_HEADER)) {
                request.getHeaders().add(TraceabilityMdcFilter.CORRELATION_HEADER, correlationId);
            }
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth instanceof JwtAuthenticationToken jwtAuth
                    && !request.getHeaders().containsKey(HttpHeaders.AUTHORIZATION)) {
                request.getHeaders().setBearerAuth(jwtAuth.getToken().getTokenValue());
            }
            return execution.execute(request, body);
        };
    }

    private static final class OtelContextThreadLocalAccessor implements ThreadLocalAccessor<Context> {
        private static final String KEY = "otel.context";

        @Override
        public Object key() {
            return KEY;
        }

        @Override
        public Context getValue() {
            return Context.current();
        }

        @Override
        public void setValue(Context value) {
            // Context.makeCurrent() returns an AutoCloseable Scope managed via restore/reset
            value.makeCurrent();
        }

        @Override
        public void setValue() {
            Context.root().makeCurrent();
        }

        @Override
        public void restore(Context previousValue) {
            previousValue.makeCurrent();
        }
    }

    private static final class MdcThreadLocalAccessor implements ThreadLocalAccessor<Map<String, String>> {
        private static final String KEY = "slf4j.mdc";

        @Override
        public Object key() {
            return KEY;
        }

        @Override
        public Map<String, String> getValue() {
            return MDC.getCopyOfContextMap();
        }

        @Override
        public void setValue(Map<String, String> value) {
            if (value != null) {
                MDC.setContextMap(value);
            } else {
                MDC.clear();
            }
        }

        @Override
        public void setValue() {
            MDC.clear();
        }
    }
}
