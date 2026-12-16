package com.amsidh.mvc.gateway.filter;

import lombok.Data;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.NettyWriteResponseFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.factory.rewrite.ModifyResponseBodyGatewayFilterFactory;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.regex.Pattern;

/**
 * Rewrites Scalar HTML spec URLs and OpenAPI server base URLs on gateway-proxied
 * documentation routes so Scalar UI and "Test Request" work behind /banking/docs/&lt;svc&gt;,
 * while streaming static Scalar JS/CSS assets zero-copy without buffering.
 */
@Component
public class DocsProxyRewriteGatewayFilterFactory
        extends AbstractGatewayFilterFactory<DocsProxyRewriteGatewayFilterFactory.Config> {

    private static final Pattern SCALAR_SPEC_URL_PATTERN =
            Pattern.compile("\"url\"\\s*:\\s*\"/v3/api-docs\"");
    private static final Pattern OPENAPI_SERVER_URL_PATTERN =
            Pattern.compile("(\"servers\"\\s*:\\s*\\[\\s*\\{\\s*\"url\"\\s*:\\s*\"https?://[^\"/]+)(\")");

    private final ModifyResponseBodyGatewayFilterFactory modifyResponseBodyFilterFactory;

    public DocsProxyRewriteGatewayFilterFactory(
            ModifyResponseBodyGatewayFilterFactory modifyResponseBodyFilterFactory) {
        super(Config.class);
        this.modifyResponseBodyFilterFactory = modifyResponseBodyFilterFactory;
    }

    @Override
    public GatewayFilter apply(Config config) {
        ModifyResponseBodyGatewayFilterFactory.Config bodyConfig =
                new ModifyResponseBodyGatewayFilterFactory.Config()
                        .setRewriteFunction(String.class, String.class, (exchange, body) -> {
                            if (body == null || body.isEmpty()) {
                                return Mono.justOrEmpty(body);
                            }
                            MediaType contentType = exchange.getResponse().getHeaders().getContentType();
                            String docsBase = stripTrailingSlash(config.getDocsBasePath());
                            String apiBase = stripTrailingSlash(config.getApiBasePath());

                            if (contentType != null && contentType.isCompatibleWith(MediaType.TEXT_HTML)) {
                                String updated = SCALAR_SPEC_URL_PATTERN.matcher(body)
                                        .replaceAll("\"url\":\"" + docsBase + "/v3/api-docs\"");
                                return Mono.just(updated);
                            }
                            if (contentType != null && contentType.isCompatibleWith(MediaType.APPLICATION_JSON)) {
                                String updated = OPENAPI_SERVER_URL_PATTERN.matcher(body)
                                        .replaceAll("$1" + apiBase + "$2");
                                return Mono.just(updated);
                            }
                            return Mono.just(body);
                        });

        GatewayFilter modifyFilter = modifyResponseBodyFilterFactory.apply(bodyConfig);
        return new OrderedDocsProxyFilter(modifyFilter);
    }

    private static String stripTrailingSlash(String value) {
        if (value == null || value.isEmpty() || "/".equals(value)) {
            return "";
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private static final class OrderedDocsProxyFilter implements GatewayFilter, Ordered {
        private final GatewayFilter delegate;

        private OrderedDocsProxyFilter(GatewayFilter delegate) {
            this.delegate = delegate;
        }

        @Override
        public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
            String path = exchange.getRequest().getURI().getRawPath();
            if (path == null || (!path.endsWith("/scalar") && !path.endsWith("/v3/api-docs"))) {
                return chain.filter(exchange);
            }
            return delegate.filter(exchange, chain);
        }

        @Override
        public int getOrder() {
            return NettyWriteResponseFilter.WRITE_RESPONSE_FILTER_ORDER - 1;
        }
    }

    @Data
    public static class Config {
        private String docsBasePath;
        private String apiBasePath = "/banking";
    }
}
