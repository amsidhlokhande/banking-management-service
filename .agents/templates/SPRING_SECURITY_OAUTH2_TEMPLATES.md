# 🛡️ Spring Security, JWT & OAuth 2.0 Canonical Templates

Used by **Slave S10 (`slaves/S10_SECURITY_OAUTH2_AGENT.md`)** across `key-manager-service`, `api-gateway`, and downstream Resource Server microservices.

---

## 1. Key Manager Service (`key-manager-service`) Core Pattern

### 1.1 Dependencies (`pom.xml`)
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
</dependency>
```
*(Includes `spring-security-oauth2-jose` with `NimbusJwtEncoder`, `NimbusJwtDecoder`, and `com.nimbusds.jose.jwk.RSAKey` / `JWKSet`.)*

### 1.2 Standard OAuth 2.0 + OIDC Endpoints Exposed
| Method | Endpoint | Purpose |
| :--- | :--- | :--- |
| `GET` | `/.well-known/openid-configuration` | Standard OIDC discovery pointing `jwks_uri`, `token_endpoint`, `revocation_endpoint` |
| `GET` | `/oauth2/jwks` & `/.well-known/jwks.json` | Public RSA-2048 `JWKSet` (`ACTIVE` + `VERIFY_ONLY` keys) for zero-secret verification |
| `POST` | `/oauth2/token` | Form/JSON token endpoint supporting `password`, `refresh_token`, and `client_credentials` |
| `POST` | `/oauth2/revoke` | Revokes refresh token / token family (`RFC 7009`) |
| `POST` | `/api/v1/auth/register` | Registers new customer credentials (`BCrypt`, returns `customerId`) |
| `GET` | `/api/v1/auth/userinfo` | Authenticated user claims (`Bearer` required) |
| `POST` | `/api/v1/keys/rotate` | Rotates active signing key (`ROLE_ADMIN` required; keeps previous public key `VERIFY_ONLY`) |

---

## 2. API Gateway Edge Authentication (`api-gateway` Reactive Resource Server)

### 2.1 Dependency (`api-gateway/pom.xml`)
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
</dependency>
```

### 2.2 `SecurityConfig.java` (WebFlux Reactive Edge Authentication)
```java
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(
            ServerHttpSecurity http,
            ServerAuthenticationEntryPoint authEntryPoint,
            ServerAccessDeniedHandler accessDeniedHandler) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(
                                "/actuator/health/**",
                                "/banking/oauth2/**",
                                "/banking/.well-known/**",
                                "/banking/api/v1/auth/token",
                                "/banking/api/v1/auth/register",
                                "/banking/api/v1/auth/refresh",
                                "/banking/api/v1/auth/revoke",
                                "/banking/docs/**"
                        ).permitAll()
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(authEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                        .jwt(Customizer.withDefaults())
                )
                .build();
    }
}
```
And configure `spring.security.oauth2.resourceserver.jwt.jwk-set-uri=${KEY_MANAGER_JWKS_URI:http://localhost:8084/oauth2/jwks}` in `application.yaml`.

---

## 3. Downstream Microservice Authorization (Servlet MVC Resource Server)

### 3.1 Dependency (`pom.xml`)
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-test</artifactId>
    <scope>test</scope>
</dependency>
```

### 3.2 `SecurityConfig.java` + `JwtRoleConverter` (`ROLE_*` + `SCOPE_*` + Custom Claims)
```java
@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final SecurityErrorResponseHandler securityErrorHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/v3/api-docs/**", "/scalar/**").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler)
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                )
                .build();
    }

    private Converter<Jwt, AbstractAuthenticationToken> jwtAuthenticationConverter() {
        return jwt -> {
            Collection<GrantedAuthority> authorities = new LinkedHashSet<>();
            List<String> roles = jwt.getClaimAsStringList("roles");
            if (roles != null) {
                roles.forEach(r -> authorities.add(new SimpleGrantedAuthority(r.startsWith("ROLE_") ? r : "ROLE_" + r)));
            }
            List<String> scopes = jwt.getClaimAsStringList("scope");
            if (scopes != null) {
                scopes.forEach(s -> authorities.add(new SimpleGrantedAuthority("SCOPE_" + s)));
            }
            return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
        };
    }
}
```

### 3.3 Service-Level Authorization & Ownership Enforcement
Combine `@PreAuthorize` for role gates with domain ownership checks in `service/impl/`:
```java
// Only KYC Officer, Bank Teller, or Admin can perform/update KYC or dormancy actions
@PreAuthorize("hasAnyRole('KYC_OFFICER', 'BANK_TELLER', 'ADMIN')")
public AccountSummaryResponse updateKyc(...) { ... }

// Validated ownership helper called in service/impl for self-service endpoints:
public void assertAccountOwnerOrStaff(String accountCustomerId) {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (SecurityContextUtils.hasAnyRole(auth, "ADMIN", "BANK_TELLER", "KYC_OFFICER", "LOAN_OFFICER", "CARD_OFFICER", "SERVICE")) {
        return;
    }
    String tokenCustomerId = SecurityContextUtils.currentCustomerId();
    if (tokenCustomerId == null || !tokenCustomerId.equals(accountCustomerId)) {
        throw new AccessDeniedException("You are only authorized to access your own banking resources.");
    }
}
```

---

## 4. Inter-Service Token Propagation (`RestClient` Bearer Relay + `client_credentials` Fallback)
```java
// Inside AsyncAndTracingConfig / RestClientCustomizer:
// 1. If an inbound ServletRequestAttributes / SecurityContext Jwt exists, relay "Authorization: Bearer <token>".
// 2. If called from background/@Async/Kafka thread with no user Jwt, fetch a cached client_credentials token from key-manager-service.
```
