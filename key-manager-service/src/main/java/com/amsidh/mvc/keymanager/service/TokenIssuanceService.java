package com.amsidh.mvc.keymanager.service;

import com.amsidh.mvc.keymanager.dto.OAuthTokenResponse;
import com.amsidh.mvc.keymanager.dto.RegisterUserRequest;
import com.amsidh.mvc.keymanager.dto.UserInfoResponse;
import com.amsidh.mvc.keymanager.entity.AuthUser;
import com.amsidh.mvc.keymanager.entity.OAuthClient;
import com.amsidh.mvc.keymanager.entity.RefreshToken;
import com.amsidh.mvc.keymanager.entity.SigningKey;
import com.amsidh.mvc.keymanager.exception.AuthSecurityException;
import com.amsidh.mvc.keymanager.repository.AuthUserRepository;
import com.amsidh.mvc.keymanager.repository.OAuthClientRepository;
import com.amsidh.mvc.keymanager.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TokenIssuanceService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthUserRepository userRepository;
    private final OAuthClientRepository clientRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RsaKeyManagerService rsaKeyManagerService;
    private final JwtEncoder jwtEncoder;
    private final PasswordEncoder passwordEncoder;

    @Value("${security.oauth2.issuer:https://api.banking.com/banking}")
    private String issuer;

    @Value("${security.oauth2.access-token-ttl-seconds:900}")
    private long defaultAccessTtl;

    @Value("${security.oauth2.refresh-token-ttl-seconds:604800}")
    private long defaultRefreshTtl;

    @Transactional(noRollbackFor = AuthSecurityException.class)
    public OAuthTokenResponse issueToken(
            String grantType,
            String clientId,
            String clientSecret,
            String username,
            String password,
            String refreshTokenValue,
            String requestedScope) {

        OAuthClient client = authenticateClient(clientId, clientSecret);
        List<String> allowedGrants = splitCsv(client.getGrantTypes());
        if (!StringUtils.hasText(grantType) || !allowedGrants.contains(grantType)) {
            throw new AuthSecurityException(HttpStatus.BAD_REQUEST, "ERR_UNSUPPORTED_GRANT_TYPE",
                    "Grant type '" + grantType + "' is not authorized for client '" + client.getClientId() + "'.",
                    "Use one of: " + client.getGrantTypes());
        }

        return switch (grantType) {
            case "password" -> handlePasswordGrant(client, username, password, requestedScope);
            case "refresh_token" -> handleRefreshGrant(client, refreshTokenValue);
            case "client_credentials" -> handleClientCredentialsGrant(client, requestedScope);
            default -> throw new AuthSecurityException(HttpStatus.BAD_REQUEST, "ERR_UNSUPPORTED_GRANT_TYPE",
                    "Unsupported grant_type: " + grantType, "Use password, refresh_token, or client_credentials.");
        };
    }

    private OAuthTokenResponse handlePasswordGrant(
            OAuthClient client, String username, String password, String requestedScope) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new AuthSecurityException(HttpStatus.BAD_REQUEST, "ERR_INVALID_REQUEST",
                    "username and password are required for grant_type=password.", "Provide valid credentials.");
        }
        AuthUser user = userRepository.findByUsername(username.trim())
                .filter(AuthUser::isEnabled)
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new AuthSecurityException(HttpStatus.UNAUTHORIZED, "ERR_INVALID_CREDENTIALS",
                        "Invalid username or password.", "Verify credentials and retry."));

        List<String> roles = splitCsv(user.getRoles());
        List<String> scopes = resolveScopes(client.getScopes(), requestedScope);
        return mintAccessAndRefreshPair(
                user.getUsername(),
                user.getCustomerId(),
                client,
                roles,
                scopes,
                UUID.randomUUID().toString()
        );
    }

    private OAuthTokenResponse handleRefreshGrant(OAuthClient client, String rawRefreshToken) {
        if (!StringUtils.hasText(rawRefreshToken)) {
            throw new AuthSecurityException(HttpStatus.BAD_REQUEST, "ERR_INVALID_REQUEST",
                    "refresh_token is required for grant_type=refresh_token.", "Provide a valid refresh_token.");
        }
        String hash = sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new AuthSecurityException(HttpStatus.UNAUTHORIZED, "ERR_INVALID_REFRESH_TOKEN",
                        "Refresh token not found or already invalidated.", "Re-authenticate via password grant."));

        if (!existing.getClientId().equals(client.getClientId())) {
            throw new AuthSecurityException(HttpStatus.UNAUTHORIZED, "ERR_CLIENT_MISMATCH",
                    "Refresh token does not belong to client.", "Authenticate with the issuing client.");
        }

        if (existing.isRevoked()) {
            // Token reuse detected — revoke entire family immediately
            refreshTokenRepository.revokeFamily(existing.getFamilyId());
            log.warn("Refresh token reuse detected for familyId={} username={}", existing.getFamilyId(), existing.getUsername());
            throw new AuthSecurityException(HttpStatus.UNAUTHORIZED, "ERR_REFRESH_TOKEN_REUSE",
                    "Refresh token has already been rotated or revoked; session family invalidated.",
                    "Re-authenticate to obtain a fresh session.");
        }

        if (existing.getExpiresAt().isBefore(Instant.now())) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new AuthSecurityException(HttpStatus.UNAUTHORIZED, "ERR_REFRESH_TOKEN_EXPIRED",
                    "Refresh token has expired.", "Re-authenticate to obtain a new refresh token.");
        }

        OAuthTokenResponse rotated = mintAccessAndRefreshPair(
                existing.getUsername(),
                existing.getCustomerId(),
                client,
                splitCsv(existing.getRoles()),
                splitSpaceOrCsv(existing.getScopes()),
                existing.getFamilyId()
        );
        existing.setRevoked(true);
        existing.setReplacedByHash(sha256Hex(rotated.refreshToken()));
        refreshTokenRepository.save(existing);
        return rotated;
    }

    private OAuthTokenResponse handleClientCredentialsGrant(OAuthClient client, String requestedScope) {
        List<String> roles = splitCsv(client.getRoles());
        List<String> scopes = resolveScopes(client.getScopes(), requestedScope);
        long ttl = client.getAccessTokenTtlSeconds() > 0 ? client.getAccessTokenTtlSeconds() : defaultAccessTtl;
        String accessToken = buildSignedJwt(client.getClientId(), null, client.getClientId(), roles, scopes, ttl);
        return OAuthTokenResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(ttl)
                .scope(String.join(" ", scopes))
                .roles(roles)
                .build();
    }

    private OAuthTokenResponse mintAccessAndRefreshPair(
            String subject,
            String customerId,
            OAuthClient client,
            List<String> roles,
            List<String> scopes,
            String familyId) {

        long accessTtl = client.getAccessTokenTtlSeconds() > 0 ? client.getAccessTokenTtlSeconds() : defaultAccessTtl;
        long refreshTtl = client.getRefreshTokenTtlSeconds() > 0 ? client.getRefreshTokenTtlSeconds() : defaultRefreshTtl;

        String accessToken = buildSignedJwt(subject, customerId, client.getClientId(), roles, scopes, accessTtl);
        String rawRefreshToken = generateOpaqueToken();
        Instant now = Instant.now();

        RefreshToken refreshEntity = RefreshToken.builder()
                .tokenHash(sha256Hex(rawRefreshToken))
                .familyId(familyId)
                .username(subject)
                .clientId(client.getClientId())
                .scopes(String.join(" ", scopes))
                .roles(String.join(",", roles))
                .customerId(customerId)
                .expiresAt(now.plusSeconds(refreshTtl))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshEntity);

        return OAuthTokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(rawRefreshToken)
                .tokenType("Bearer")
                .expiresIn(accessTtl)
                .scope(String.join(" ", scopes))
                .customerId(customerId)
                .roles(roles)
                .build();
    }

    private String buildSignedJwt(
            String subject,
            String customerId,
            String clientId,
            List<String> roles,
            List<String> scopes,
            long ttlSeconds) {

        SigningKey activeKey = rsaKeyManagerService.getOrCreateActiveSigningKey();
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .issuer(issuer)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttlSeconds))
                .claim("client_id", clientId)
                .claim("roles", roles)
                .claim("scope", scopes);

        if (StringUtils.hasText(customerId)) {
            claims.claim("customerId", customerId);
        }

        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(activeKey.getKid())
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    @Transactional
    public void revokeRefreshToken(String rawRefreshToken, String clientId, String clientSecret) {
        authenticateClient(clientId, clientSecret);
        if (!StringUtils.hasText(rawRefreshToken)) {
            return;
        }
        refreshTokenRepository.findByTokenHash(sha256Hex(rawRefreshToken)).ifPresent(token -> {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
        });
    }

    @Transactional
    public UserInfoResponse registerCustomer(RegisterUserRequest request) {
        if (userRepository.existsByUsername(request.username().trim())) {
            throw new AuthSecurityException(HttpStatus.CONFLICT, "ERR_USERNAME_EXISTS",
                    "Username '" + request.username() + "' is already registered.",
                    "Choose a unique username.");
        }
        String customerId = StringUtils.hasText(request.customerId())
                ? request.customerId().trim()
                : "CUST-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();

        AuthUser created = AuthUser.builder()
                .username(request.username().trim())
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName().trim())
                .email(request.email().trim())
                .customerId(customerId)
                .roles("ROLE_CUSTOMER")
                .enabled(true)
                .build();
        userRepository.save(created);
        return new UserInfoResponse(
                created.getUsername(),
                created.getFullName(),
                created.getEmail(),
                created.getCustomerId(),
                List.of("ROLE_CUSTOMER"),
                List.of("openid", "banking.read", "banking.write")
        );
    }

    @Transactional(readOnly = true)
    public UserInfoResponse getUserInfo(String username, List<String> tokenRoles, List<String> tokenScopes, String customerId) {
        return userRepository.findByUsername(username)
                .map(u -> new UserInfoResponse(u.getUsername(), u.getFullName(), u.getEmail(),
                        u.getCustomerId(), splitCsv(u.getRoles()), tokenScopes))
                .orElseGet(() -> new UserInfoResponse(username, username, null, customerId, tokenRoles, tokenScopes));
    }

    private OAuthClient authenticateClient(String clientId, String clientSecret) {
        if (!StringUtils.hasText(clientId) || !StringUtils.hasText(clientSecret)) {
            throw new AuthSecurityException(HttpStatus.UNAUTHORIZED, "ERR_INVALID_CLIENT",
                    "Client credentials (client_id & client_secret) are required.",
                    "Provide client credentials via HTTP Basic or form/JSON fields.");
        }
        return clientRepository.findByClientId(clientId.trim())
                .filter(OAuthClient::isEnabled)
                .filter(c -> passwordEncoder.matches(clientSecret, c.getClientSecretHash()))
                .orElseThrow(() -> new AuthSecurityException(HttpStatus.UNAUTHORIZED, "ERR_INVALID_CLIENT",
                        "Invalid OAuth2 client_id or client_secret.",
                        "Verify OAuth2 client credentials."));
    }

    private static List<String> resolveScopes(String allowedScopesCsv, String requestedScope) {
        List<String> allowed = splitSpaceOrCsv(allowedScopesCsv);
        if (!StringUtils.hasText(requestedScope)) {
            return allowed;
        }
        List<String> requested = splitSpaceOrCsv(requestedScope);
        List<String> intersected = requested.stream().filter(allowed::contains).toList();
        return intersected.isEmpty() ? allowed : intersected;
    }

    private static List<String> splitCsv(String raw) {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split(",")).map(String::trim).filter(StringUtils::hasText).toList();
    }

    private static List<String> splitSpaceOrCsv(String raw) {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,\\s]+")).map(String::trim).filter(StringUtils::hasText).toList();
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
