package com.amsidh.mvc.gateway;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class ApiGatewayRoutingTest {

    private static HttpServer mockServer;
    private static int mockPort;
    private static RSAKey rsaJwk;

    @DynamicPropertySource
    static void registerDownstreamRoutes(DynamicPropertyRegistry registry) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();
        rsaJwk = new RSAKey.Builder((RSAPublicKey) kp.getPublic())
                .privateKey((RSAPrivateKey) kp.getPrivate())
                .keyID("test-kid-1")
                .build();

        mockServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockPort = mockServer.getAddress().getPort();

        mockServer.createContext("/oauth2/jwks", exchange ->
                writeJson(exchange, 200, new JWKSet(rsaJwk.toPublicJWK()).toString()));

        mockServer.createContext("/oauth2/token", exchange ->
                writeJson(exchange, 200, "{\"access_token\":\"stub-token\",\"token_type\":\"Bearer\"}"));

        mockServer.createContext("/api/v1/accounts", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String corrId = exchange.getRequestHeaders().getFirst("X-Correlation-Id");
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            if (path.endsWith("/validation-422")) {
                writeJson(exchange, 422, "{\"status\":422,\"errorCode\":\"ERR_ACCOUNT_DORMANT\"}");
                return;
            }
            if (path.endsWith("/boom-503")) {
                writeJson(exchange, 503, "{\"status\":503,\"error\":\"DOWN\"}");
                return;
            }
            String body = String.format(
                    "{\"service\":\"account-service\",\"path\":\"%s\",\"correlationId\":\"%s\",\"hasBearer\":%b}",
                    path, corrId, auth != null && auth.startsWith("Bearer "));
            writeJson(exchange, 200, body);
        });

        mockServer.createContext("/api/v1/loans", exchange -> {
            String body = String.format("{\"service\":\"loan-service\",\"path\":\"%s\"}", exchange.getRequestURI().getPath());
            writeJson(exchange, 200, body);
        });

        mockServer.createContext("/api/v1/cards", exchange -> {
            String body = String.format("{\"service\":\"card-service\",\"path\":\"%s\"}", exchange.getRequestURI().getPath());
            writeJson(exchange, 200, body);
        });

        mockServer.createContext("/v3/api-docs", exchange ->
                writeJson(exchange, 200, "{\"openapi\":\"3.0.1\",\"servers\":[{\"url\":\"https://localhost\"}],\"info\":{\"title\":\"account-service API\"}}"));

        mockServer.createContext("/scalar", exchange -> {
            byte[] bytes = "<script src=\"scalar/scalar.js\"></script><script>Scalar.createApiReference('#app', {\"url\":\"/v3/api-docs\"})</script>"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        mockServer.createContext("/scalar/scalar.js", exchange -> {
            byte[] bytes = ("// scalar-bundle " + "x".repeat(400_000)).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/javascript");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        mockServer.start();

        String baseUrl = "http://127.0.0.1:" + mockPort;
        registry.add("ACCOUNT_SERVICE_URL", () -> baseUrl);
        registry.add("LOAN_SERVICE_URL", () -> baseUrl);
        registry.add("CARD_SERVICE_URL", () -> baseUrl);
        registry.add("KEY_MANAGER_SERVICE_URL", () -> baseUrl);
        registry.add("KEY_MANAGER_JWKS_URI", () -> baseUrl + "/oauth2/jwks");
    }

    @AfterAll
    static void tearDown() {
        if (mockServer != null) {
            mockServer.stop(0);
        }
    }

    private static void writeJson(com.sun.net.httpserver.HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String signJwt(String subject, List<String> roles) throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .jwtID(UUID.randomUUID().toString())
                .subject(subject)
                .issuer("https://api.banking.com/banking")
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(300)))
                .claim("roles", roles)
                .claim("scope", List.of("banking.read", "banking.write"))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(rsaJwk.getKeyID()).type(JOSEObjectType.JWT).build(),
                claims);
        jwt.sign(new RSASSASigner(rsaJwk));
        return jwt.serialize();
    }

    @Autowired
    private WebTestClient webTestClient;

    @LocalServerPort
    private int localPort;

    @Test
    void shouldRejectUnauthenticatedBusinessRequestWith401AndPermitPublicOAuthEndpoints() {
        WebTestClient.bindToServer()
                .baseUrl("http://127.0.0.1:" + localPort)
                .build()
                .get()
                .uri("/banking/api/v1/accounts/ACC-1001")
                .header("Origin", "http://localhost:5500")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().exists("Access-Control-Allow-Origin")
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.errorCode").isEqualTo("ERR_UNAUTHORIZED");

        webTestClient.get()
                .uri("/banking/portal/ARCHITECTURE_PORTAL.html")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get()
                .uri("/banking/portal/API_STEP_BY_STEP_TESTING_GUIDE.html")
                .exchange()
                .expectStatus().isOk();

        webTestClient.post()
                .uri("/banking/oauth2/token")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.access_token").isEqualTo("stub-token");
    }

    @Test
    void shouldRouteAccountsContextPathWithBearerJwtAndPropagateCorrelationId() throws Exception {
        String token = signJwt("teller1", List.of("ROLE_BANK_TELLER"));
        webTestClient.get()
                .uri("/banking/api/v1/accounts/ACC-1001")
                .header("Authorization", "Bearer " + token)
                .header("X-Correlation-Id", "corr-gw-test-123")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlation-Id", "corr-gw-test-123")
                .expectBody()
                .jsonPath("$.service").isEqualTo("account-service")
                .jsonPath("$.path").isEqualTo("/api/v1/accounts/ACC-1001")
                .jsonPath("$.correlationId").isEqualTo("corr-gw-test-123")
                .jsonPath("$.hasBearer").isEqualTo(true);
    }

    @Test
    void shouldRouteLoansAndCardsThroughUnifiedGatewayContext() throws Exception {
        String token = signJwt("meera.customer", List.of("ROLE_CUSTOMER"));
        webTestClient.get()
                .uri("/banking/api/v1/loans/account/ACC-1001")
                .header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-Correlation-Id")
                .expectBody()
                .jsonPath("$.service").isEqualTo("loan-service")
                .jsonPath("$.path").isEqualTo("/api/v1/loans/account/ACC-1001");

        webTestClient.get()
                .uri("/banking/api/v1/cards/account/ACC-1001")
                .header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.service").isEqualTo("card-service")
                .jsonPath("$.path").isEqualTo("/api/v1/cards/account/ACC-1001");
    }

    @Test
    void shouldPassThroughDownstream4xxWithoutTriggeringCircuitBreakerFallback() throws Exception {
        String token = signJwt("meera.customer", List.of("ROLE_CUSTOMER"));
        webTestClient.get()
                .uri("/banking/api/v1/accounts/validation-422")
                .header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.errorCode").isEqualTo("ERR_ACCOUNT_DORMANT");
    }

    @Test
    void shouldTriggerUniform8KeyFallbackOnDownstream503() throws Exception {
        String token = signJwt("meera.customer", List.of("ROLE_CUSTOMER"));
        webTestClient.get()
                .uri("/banking/api/v1/accounts/boom-503")
                .header("Authorization", "Bearer " + token)
                .header("X-Correlation-Id", "corr-fb-503")
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.error").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.errorCode").isEqualTo("ERR_GATEWAY_DOWNSTREAM_UNAVAILABLE")
                .jsonPath("$.service").isEqualTo("api-gateway")
                .jsonPath("$.correlationId").isEqualTo("corr-fb-503");
    }

    @Test
    void shouldRewriteOpenApiDocsAndScalarHtmlRoutesCleanly() {
        webTestClient.get()
                .uri("/banking/docs/account-service/v3/api-docs")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.info.title").isEqualTo("account-service API")
                .jsonPath("$.servers[0].url").isEqualTo("https://localhost/banking");

        webTestClient.get()
                .uri("/banking/docs/account-service/scalar")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(html -> org.junit.jupiter.api.Assertions.assertTrue(
                        html.contains("\"url\":\"/banking/docs/account-service/v3/api-docs\""),
                        "Expected rewritten Scalar spec URL in HTML: " + html));

        webTestClient.get()
                .uri("/banking/docs/account-service/scalar/scalar.js")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .consumeWith(res -> org.junit.jupiter.api.Assertions.assertTrue(
                        res.getResponseBody() != null && res.getResponseBody().length > 400_000,
                        "Expected large scalar.js bundle to stream without buffer truncation"));
    }
}
