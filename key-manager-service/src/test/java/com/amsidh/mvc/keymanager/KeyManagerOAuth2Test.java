package com.amsidh.mvc.keymanager;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class KeyManagerOAuth2Test {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldExposeDiscoveryAndJwksPublicly() throws Exception {
        mockMvc.perform(get("/.well-known/openid-configuration"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token_endpoint").exists())
                .andExpect(jsonPath("$.jwks_uri").exists());

        mockMvc.perform(get("/oauth2/jwks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"));
    }

    @Test
    void shouldIssueAccessAndRotateRefreshTokensAndDetectReuse() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "password")
                        .param("client_id", "banking-portal-client")
                        .param("client_secret", "banking-portal-secret")
                        .param("username", "meera.customer")
                        .param("password", "Customer@123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.refresh_token").isNotEmpty())
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.customer_id").value("CUST-021E9D3B"))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.get("access_token").asText();
        String refreshToken1 = loginJson.get("refresh_token").asText();

        mockMvc.perform(get("/api/v1/auth/userinfo")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("meera.customer"))
                .andExpect(jsonPath("$.customerId").value("CUST-021E9D3B"));

        MvcResult refreshResult = mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("client_id", "banking-portal-client")
                        .param("client_secret", "banking-portal-secret")
                        .param("refresh_token", refreshToken1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.refresh_token").isNotEmpty())
                .andReturn();

        String refreshToken2 = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("refresh_token").asText();

        // Reusing already rotated refreshToken1 must be rejected and invalidate the token family
        mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("client_id", "banking-portal-client")
                        .param("client_secret", "banking-portal-secret")
                        .param("refresh_token", refreshToken1))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_REFRESH_TOKEN_REUSE"));

        mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("client_id", "banking-portal-client")
                        .param("client_secret", "banking-portal-secret")
                        .param("refresh_token", refreshToken2))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldIssueClientCredentialsTokenAndEnforceAdminKeyRotation() throws Exception {
        MvcResult tellerLogin = mockMvc.perform(post("/api/v1/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grant_type": "password",
                                  "client_id": "banking-portal-client",
                                  "client_secret": "banking-portal-secret",
                                  "username": "teller1",
                                  "password": "BankTeller@123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String tellerToken = objectMapper.readTree(tellerLogin.getResponse().getContentAsString())
                .get("access_token").asText();

        // Teller (non-admin) cannot rotate signing keys
        mockMvc.perform(post("/api/v1/keys/rotate")
                        .header("Authorization", "Bearer " + tellerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        // Admin token CAN rotate signing keys while keeping prior key VERIFY_ONLY
        MvcResult adminLogin = mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "password")
                        .param("client_id", "banking-portal-client")
                        .param("client_secret", "banking-portal-secret")
                        .param("username", "admin1")
                        .param("password", "BankAdmin@123"))
                .andExpect(status().isOk())
                .andReturn();

        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .get("access_token").asText();

        mockMvc.perform(post("/api/v1/keys/rotate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeKid").isNotEmpty())
                .andExpect(jsonPath("$.verifyOnlyKeyCount", greaterThanOrEqualTo(1)));

        mockMvc.perform(post("/oauth2/token")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "client_credentials")
                        .param("client_id", "loan-service-client")
                        .param("client_secret", "loan-service-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_SERVICE"));
    }

    @Test
    void shouldRegisterCustomerAndAuthenticateNewUser() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "priya.patil",
                                  "password": "StrongPass@123",
                                  "fullName": "Priya Patil",
                                  "email": "priya@example.com"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").isNotEmpty())
                .andExpect(jsonPath("$.roles[0]").value("ROLE_CUSTOMER"));

        mockMvc.perform(get("/api/v1/auth/userinfo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_UNAUTHORIZED"));
    }
}
