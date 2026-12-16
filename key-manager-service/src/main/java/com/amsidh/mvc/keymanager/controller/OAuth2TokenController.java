package com.amsidh.mvc.keymanager.controller;

import com.amsidh.mvc.keymanager.dto.OAuthTokenJsonRequest;
import com.amsidh.mvc.keymanager.dto.OAuthTokenResponse;
import com.amsidh.mvc.keymanager.dto.RegisterUserRequest;
import com.amsidh.mvc.keymanager.dto.UserInfoResponse;
import com.amsidh.mvc.keymanager.service.TokenIssuanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Tag(name = "OAuth 2.0 Token & Auth", description = "Access/Refresh Token issuance, revocation, customer registration, and userinfo")
public class OAuth2TokenController {

    private final TokenIssuanceService tokenIssuanceService;

    @PostMapping(value = {"/oauth2/token", "/api/v1/auth/token"}, consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @Operation(summary = "Issue OAuth 2.0 Access & Refresh tokens (form-urlencoded)")
    public ResponseEntity<OAuthTokenResponse> issueTokenForm(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam("grant_type") String grantType,
            @RequestParam(value = "client_id", required = false) String clientId,
            @RequestParam(value = "client_secret", required = false) String clientSecret,
            @RequestParam(value = "username", required = false) String username,
            @RequestParam(value = "password", required = false) String password,
            @RequestParam(value = "refresh_token", required = false) String refreshToken,
            @RequestParam(value = "scope", required = false) String scope) {
        String[] resolvedClient = resolveClientCredentials(authorization, clientId, clientSecret);
        return ResponseEntity.ok(tokenIssuanceService.issueToken(
                grantType, resolvedClient[0], resolvedClient[1], username, password, refreshToken, scope));
    }

    @PostMapping(value = {"/oauth2/token", "/api/v1/auth/token"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Issue OAuth 2.0 Access & Refresh tokens (JSON payload)")
    public ResponseEntity<OAuthTokenResponse> issueTokenJson(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody OAuthTokenJsonRequest req) {
        String[] resolvedClient = resolveClientCredentials(authorization, req.clientId(), req.clientSecret());
        return ResponseEntity.ok(tokenIssuanceService.issueToken(
                req.grantType(), resolvedClient[0], resolvedClient[1],
                req.username(), req.password(), req.refreshToken(), req.scope()));
    }

    @PostMapping(value = {"/oauth2/revoke", "/api/v1/auth/revoke"}, consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @Operation(summary = "Revoke an active refresh token")
    public ResponseEntity<Map<String, String>> revokeTokenForm(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(value = "client_id", required = false) String clientId,
            @RequestParam(value = "client_secret", required = false) String clientSecret,
            @RequestParam("token") String token) {
        String[] resolvedClient = resolveClientCredentials(authorization, clientId, clientSecret);
        tokenIssuanceService.revokeRefreshToken(token, resolvedClient[0], resolvedClient[1]);
        return ResponseEntity.ok(Map.of("status", "revoked"));
    }

    @PostMapping(value = {"/oauth2/revoke", "/api/v1/auth/revoke"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Revoke an active refresh token (JSON)")
    public ResponseEntity<Map<String, String>> revokeTokenJson(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody Map<String, String> body) {
        String[] resolvedClient = resolveClientCredentials(authorization, body.get("client_id"), body.get("client_secret"));
        tokenIssuanceService.revokeRefreshToken(body.get("token"), resolvedClient[0], resolvedClient[1]);
        return ResponseEntity.ok(Map.of("status", "revoked"));
    }

    @PostMapping("/api/v1/auth/register")
    @Operation(summary = "Register new customer user credentials")
    public ResponseEntity<UserInfoResponse> register(@Valid @RequestBody RegisterUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tokenIssuanceService.registerCustomer(request));
    }

    @GetMapping("/api/v1/auth/userinfo")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Inspect authenticated principal claims from current Bearer JWT")
    public ResponseEntity<UserInfoResponse> userInfo(@AuthenticationPrincipal Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        List<String> scopes = jwt.getClaimAsStringList("scope");
        return ResponseEntity.ok(tokenIssuanceService.getUserInfo(
                jwt.getSubject(),
                roles == null ? List.of() : roles,
                scopes == null ? List.of() : scopes,
                jwt.getClaimAsString("customerId")));
    }

    private static String[] resolveClientCredentials(String authorizationHeader, String clientId, String clientSecret) {
        if (StringUtils.hasText(authorizationHeader) && authorizationHeader.startsWith("Basic ")) {
            try {
                String decoded = new String(
                        Base64.getDecoder().decode(authorizationHeader.substring(6).trim()),
                        StandardCharsets.UTF_8);
                int colon = decoded.indexOf(':');
                if (colon > 0) {
                    return new String[]{decoded.substring(0, colon), decoded.substring(colon + 1)};
                }
            } catch (IllegalArgumentException ignored) {
                // Fall through to form/JSON parameters
            }
        }
        return new String[]{clientId, clientSecret};
    }
}
