CREATE TABLE IF NOT EXISTS auth_users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(80) NOT NULL,
    password_hash VARCHAR(120) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL,
    customer_id VARCHAR(50),
    roles VARCHAR(300) NOT NULL,
    enabled BIT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    PRIMARY KEY (id),
    CONSTRAINT uk_auth_users_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS oauth_clients (
    id BIGINT NOT NULL AUTO_INCREMENT,
    client_id VARCHAR(80) NOT NULL,
    client_secret_hash VARCHAR(120) NOT NULL,
    grant_types VARCHAR(200) NOT NULL,
    scopes VARCHAR(255) NOT NULL,
    roles VARCHAR(255) NOT NULL,
    access_token_ttl_seconds BIGINT NOT NULL DEFAULT 900,
    refresh_token_ttl_seconds BIGINT NOT NULL DEFAULT 604800,
    enabled BIT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    PRIMARY KEY (id),
    CONSTRAINT uk_oauth_clients_client_id UNIQUE (client_id)
);

CREATE TABLE IF NOT EXISTS signing_keys (
    id BIGINT NOT NULL AUTO_INCREMENT,
    kid VARCHAR(64) NOT NULL,
    algorithm VARCHAR(16) NOT NULL,
    public_key_pem TEXT NOT NULL,
    private_key_pem TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    activated_at TIMESTAMP(6) NOT NULL,
    retired_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    PRIMARY KEY (id),
    CONSTRAINT uk_signing_keys_kid UNIQUE (kid)
);

CREATE TABLE IF NOT EXISTS refresh_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    token_hash VARCHAR(128) NOT NULL,
    family_id VARCHAR(64) NOT NULL,
    username VARCHAR(80),
    client_id VARCHAR(80) NOT NULL,
    scopes VARCHAR(255) NOT NULL,
    roles VARCHAR(300) NOT NULL,
    customer_id VARCHAR(50),
    expires_at TIMESTAMP(6) NOT NULL,
    revoked BIT(1) NOT NULL DEFAULT 0,
    replaced_by_hash VARCHAR(128),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    INDEX idx_refresh_tokens_family (family_id)
);
