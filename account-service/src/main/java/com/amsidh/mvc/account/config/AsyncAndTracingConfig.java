package com.amsidh.mvc.account.config;

import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import io.opentelemetry.context.Context;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Configures context-propagating async executors and instrumented HTTP RestClient.
 * Guarantees OpenTelemetry trace/span and SLF4J MDC correlationId survive thread hops.
 */
@Configuration
public class AsyncAndTracingConfig {

    @Bean(name = "tracedAsyncExecutor")
    public Executor tracedAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(16);
        executor.setMaxPoolSize(64);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("traced-async-");
        executor.setTaskDecorator(compositeTracingAndMdcDecorator());
        executor.initialize();
        return executor;
    }

    @Bean(name = "tracedExecutorService", destroyMethod = "shutdown")
    public ExecutorService tracedExecutorService() {
        ContextSnapshotFactory snapshotFactory = ContextSnapshotFactory.builder().build();
        ExecutorService otelWrapped = Context.taskWrapping(Executors.newVirtualThreadPerTaskExecutor());
        return ContextExecutorService.wrap(otelWrapped, snapshotFactory::captureAll);
    }

    @Bean
    public RestClient observedRestClient(RestClient.Builder builder) {
        return builder.build();
    }

    private TaskDecorator compositeTracingAndMdcDecorator() {
        ContextPropagatingTaskDecorator micDecorator = new ContextPropagatingTaskDecorator();
        return runnable -> {
            Map<String, String> callerMdc = MDC.getCopyOfContextMap();
            Context otelContext = Context.current();
            Runnable decoratedWithMicrometer = micDecorator.decorate(runnable);
            Runnable decoratedWithOtel = otelContext.wrap(decoratedWithMicrometer);
            return () -> {
                Map<String, String> previousMdc = MDC.getCopyOfContextMap();
                try {
                    if (callerMdc != null) {
                        MDC.setContextMap(callerMdc);
                    }
                    decoratedWithOtel.run();
                } finally {
                    if (previousMdc != null) {
                        MDC.setContextMap(previousMdc);
                    } else {
                        MDC.clear();
                    }
                }
            };
        };
    }
}
