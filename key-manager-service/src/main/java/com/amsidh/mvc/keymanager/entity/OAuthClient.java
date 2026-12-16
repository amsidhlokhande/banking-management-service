package com.amsidh.mvc.keymanager.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "oauth_clients")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OAuthClient extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_id", nullable = false, unique = true, length = 80)
    private String clientId;

    @Column(name = "client_secret_hash", nullable = false, length = 120)
    private String clientSecretHash;

    @Column(name = "grant_types", nullable = false, length = 200)
    private String grantTypes;

    @Column(name = "scopes", nullable = false, length = 255)
    private String scopes;

    @Column(name = "roles", nullable = false, length = 255)
    private String roles;

    @Column(name = "access_token_ttl_seconds", nullable = false)
    private long accessTokenTtlSeconds;

    @Column(name = "refresh_token_ttl_seconds", nullable = false)
    private long refreshTokenTtlSeconds;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;
}
