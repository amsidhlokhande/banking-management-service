package com.amsidh.mvc.keymanager.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record OAuthTokenJsonRequest(
        @JsonProperty("grant_type") String grantType,
        @JsonProperty("client_id") String clientId,
        @JsonProperty("client_secret") String clientSecret,
        String username,
        String password,
        @JsonProperty("refresh_token") String refreshToken,
        String scope
) {
}
