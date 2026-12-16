package com.amsidh.mvc.keymanager.controller;

import com.amsidh.mvc.keymanager.dto.KeyRotationResponse;
import com.amsidh.mvc.keymanager.service.RsaKeyManagerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Tag(name = "JWKS & Key Management", description = "OIDC Discovery, Public RSA JWK Set, and Key Rotation")
public class JwksDiscoveryController {

    private final RsaKeyManagerService rsaKeyManagerService;

    @Value("${security.oauth2.issuer:https://api.banking.com/banking}")
    private String issuer;

    @GetMapping("/.well-known/openid-configuration")
    @Operation(summary = "OpenID Connect Discovery document")
    public Map<String, Object> openIdConfiguration() {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("issuer", issuer);
        doc.put("token_endpoint", issuer + "/oauth2/token");
        doc.put("revocation_endpoint", issuer + "/oauth2/revoke");
        doc.put("userinfo_endpoint", issuer + "/api/v1/auth/userinfo");
        doc.put("jwks_uri", issuer + "/oauth2/jwks");
        doc.put("grant_types_supported", List.of("password", "refresh_token", "client_credentials"));
        doc.put("id_token_signing_alg_values_supported", List.of("RS256"));
        doc.put("scopes_supported", List.of("openid", "banking.read", "banking.write", "internal.read"));
        return doc;
    }

    @GetMapping({"/oauth2/jwks", "/.well-known/jwks.json"})
    @Operation(summary = "Expose active and verify-only RSA public keys as standard JWKS")
    public Map<String, Object> jwks() {
        return rsaKeyManagerService.publicJwkSet().toJSONObject();
    }

    @PostMapping("/api/v1/keys/rotate")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Rotate active RSA-2048 signing key (Admin only)")
    public ResponseEntity<KeyRotationResponse> rotateSigningKey() {
        return ResponseEntity.ok(rsaKeyManagerService.rotateActiveKey());
    }
}
