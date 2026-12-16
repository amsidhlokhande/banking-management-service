package com.amsidh.mvc.card.security;

import com.amsidh.mvc.card.exception.CommonErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Stateless OAuth 2.0 JWT Resource Server and RBAC method security configuration for card-service.
 */
@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final ObjectMapper objectMapper;

    @Value("${spring.application.name:card-service}")
    private String serviceName;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/actuator/health/**",
                                "/actuator/info",
                                "/actuator/prometheus",
                                "/v3/api-docs/**",
                                "/scalar",
                                "/scalar/**"
                        ).permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint((req, res, ex) -> writeError(
                                req, res, HttpStatus.UNAUTHORIZED, "ERR_UNAUTHORIZED",
                                "Missing, expired, or invalid Bearer access token.",
                                "Obtain a valid Bearer token from key-manager-service and retry."))
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) -> writeError(
                                req, res, HttpStatus.UNAUTHORIZED, "ERR_UNAUTHORIZED",
                                "Authentication is required to access this card endpoint.",
                                "Provide a valid Authorization: Bearer <token> header."))
                        .accessDeniedHandler((req, res, accessEx) -> writeError(
                                req, res, HttpStatus.FORBIDDEN, "ERR_FORBIDDEN",
                                "Insufficient privileges or card ownership violation.",
                                "Verify your assigned role and card customer ownership."))
                );
        return http.build();
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Set<GrantedAuthority> authorities = new LinkedHashSet<>();
            addAuthorities(authorities, jwt.getClaimAsStringList("roles"));
            addAuthorities(authorities, jwt.getClaimAsStringList("authorities"));
            return authorities;
        });
        return converter;
    }

    private void addAuthorities(Set<GrantedAuthority> target, Collection<String> raw) {
        if (raw == null) {
            return;
        }
        for (String role : raw) {
            if (role != null && !role.isBlank()) {
                String normalized = role.startsWith("ROLE_") ? role : "ROLE_" + role;
                target.add(new SimpleGrantedAuthority(normalized));
            }
        }
    }

    private void writeError(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String errorCode,
            String message,
            String hint) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        CommonErrorResponse body = CommonErrorResponse.builder()
                .timestamp(Instant.now())
                .status(status.value())
                .error(status.name())
                .errorCode(errorCode)
                .message(message)
                .service(serviceName)
                .path(request.getRequestURI())
                .correlationId(MDC.get("correlationId"))
                .remediationHint(hint)
                .build();
        objectMapper.writeValue(response.getWriter(), body);
    }
}
