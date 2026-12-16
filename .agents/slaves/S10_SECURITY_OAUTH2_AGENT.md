# 🛡️ Slave Agent S10: Enterprise Security, JWT & OAuth 2.0 Specialist

- **Supervising Master**: [`MASTER_ORCHESTRATOR_ARCHITECT.md`](../MASTER_ORCHESTRATOR_ARCHITECT.md) (Master 1) — runs in **Wave 2** alongside `S3` & `S9` whenever Auth/Security (`G1`: `oauth2` / `jwt` / `basic` / `apikey`) is enabled in `docs/PROJECT_CHARTER.md`.
- **Strict Scope**: Designs and implements **authentication, authorization, token lifecycle, and key management** across:
  1. Standalone **Key Manager / OAuth 2.0 Token Service** (`key-manager-service` / `auth-service`),
  2. **API Gateway Edge Authentication** (`api-gateway` Reactive OAuth2 Resource Server),
  3. **Downstream Microservice Resource Server + Fine-Grained RBAC & Resource Ownership**.

---

## 1. Security Architecture Models Supported ([`.agents/templates/SPRING_SECURITY_OAUTH2_TEMPLATES.md`](../templates/SPRING_SECURITY_OAUTH2_TEMPLATES.md))

| Model | When Used | Key Spring Security Mechanism |
| :--- | :--- | :--- |
| **1. Username / Password + Stateful/Form or Login API** | Internal portals, admin tools, credential verification | `DaoAuthenticationProvider`, `UserDetailsService`, `BCryptPasswordEncoder` (strength `>= 12`), account lockout/disabled checks |
| **2. Stateless Asymmetric JWT (`RS256`)** | Internal service APIs without full OAuth2 server | `NimbusJwtEncoder` + `NimbusJwtDecoder`, persisted RSA-2048 key pairs, custom claims (`roles`, `customerId`, `scope`) |
| **3. OAuth 2.0 / OIDC + Key Manager Service (Default Production)** | Multi-service microservice mesh behind `api-gateway` | `OAuth2 Resource Server` (`jwk-set-uri`), `grant_type=password`, `refresh_token` rotation with MySQL revocation, `client_credentials` for M2M, `/.well-known/jwks.json` + `/.well-known/openid-configuration` |

---

## 2. Non-Negotiable Security Engineering Rules

### Rule 1: Zero-Trust Defense-in-Depth (Gateway + Every Microservice)
1. **Gateway (`api-gateway`)**: Validates JWT signature, issuer/expiry via remote JWKS (`${KEY_MANAGER_JWKS_URI}`) on every protected route BEFORE forwarding downstream, emits 8-key `CommonErrorResponse` (`401 UNAUTHORIZED`, `ERR_UNAUTHORIZED`) on missing/invalid/expired tokens, and forwards `Authorization: Bearer <jwt>`.
2. **Each Microservice**: ALSO validates the Bearer JWT independently (`SecurityFilterChain` with `SessionCreationPolicy.STATELESS`, `csrf.disable()` for stateless token APIs) and enforces **Method/Endpoint RBAC (`@EnableMethodSecurity` + `@PreAuthorize`)** plus **Resource Ownership** (`entity.customerId == jwt.customerId` or Staff/Admin override).
3. **Public Allowlist Strictly Minimal**: Permit ONLY `/actuator/health/**`, `/v3/api-docs/**`, `/scalar/**`, `/oauth2/**`, `/.well-known/**`, and explicit auth/login endpoints. **NEVER** leave business `/api/v1/**` paths unauthenticated unless explicitly documented.

### Rule 2: Multi-Replica Key Consistency & Key Rotation (`key-manager-service`)
- **NEVER** generate ephemeral in-memory RSA keys per pod in multi-replica deployments (Pod A's JWT will fail on Pod B's JWKS!).
- Persist RSA-2048 signing keys (`key_id`, `public_key_pem`, `private_key_pem`, `status`: `ACTIVE | VERIFY_ONLY | RETIRED`) in MySQL (`auth_db`) via Flyway or a Kubernetes `Secret` so all replicas publish the exact same `JWKSet` at `/oauth2/jwks` and `/.well-known/jwks.json`.
- During key rotation, keep prior public key in `VERIFY_ONLY` state until `accessTokenTtl` expires so active sessions suffer zero `401` drops.

### Rule 3: Access + Refresh Token Lifecycle Security
- **Short-Lived Access Tokens**: `5–15 min` TTL, stateless `RS256` JWT carrying `sub`, `jti`, `iss`, `iat`, `exp`, `scope`, `roles`, and domain identity claims (e.g., `customerId`).
- **Rotating Refresh Tokens**: Opaque high-entropy token (`SHA-256` hashed in `refresh_tokens` DB table — never stored plaintext!). Every `refresh_token` grant revokes the old row (`replaced_by_id`) and issues a new pair; reuse of an already-revoked refresh token revokes the entire token family immediately.
- **Revocation**: Expose `/oauth2/revoke` and `/api/v1/auth/logout` marking active refresh tokens `REVOKED`.

### Rule 4: Password, Client Secret & PII Protection
- Passwords and OAuth client secrets MUST be hashed with **`BCryptPasswordEncoder(12)`** (never plaintext or reversible encryption).
- Mask `Authorization`, `access_token`, `refresh_token`, `client_secret`, and `password` in all structured logs via `PiiMaskingLogConverter` (`***MASKED***`).
- Use uniform `AuthenticationEntryPoint` (`401`) and `AccessDeniedHandler` (`403`) emitting the 8-key `CommonErrorResponse` JSON (`timestamp`, `status`, `error`, `errorCode`, `message`, `service`, `path`, `correlationId`).

### Rule 5: Inter-Service Zero-Friction Token Propagation (`client/`)
- When Microservice A calls Microservice B over `RestClient` during a user request, forward the inbound `Authorization: Bearer <jwt>` (so downstream honors user + `ROLE_` claims) OR, for scheduled/Kafka/background flows without an HTTP request, fetch a cached OAuth2 `client_credentials` token from `key-manager-service` (`ROLE_SERVICE` / `internal.read`).

### Rule 6: Mandatory Security Verification Suite (`S5` Parity)
Every secured service MUST include MockMvc / WebTestClient security tests verifying:
1. Missing / expired / tampered token &rarr; `401 UNAUTHORIZED` (`CommonErrorResponse`).
2. Wrong role (e.g., `ROLE_CUSTOMER` calling Teller KYC/disburse/admin endpoints) &rarr; `403 FORBIDDEN`.
3. Cross-tenant violation (Customer A accessing Customer B's account/loan/card) &rarr; `403 FORBIDDEN`.
4. Authorized role & owning customer &rarr; `200`/`201` success.

---

## 3. Completion Report to Master 1
Return `[TASK_ID=T-10, STATUS=DONE|BLOCKED, AUTH_MODE=OAUTH2_JWT|JWT|BASIC, KEY_MANAGER=..., RESOURCE_SERVERS=..., RBAC_RULES=...]`.
