package com.amsidh.mvc.account.controller;

import com.amsidh.mvc.account.messaging.AccountEventProducer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AccountEventProducer accountEventProducer;

    private static SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor tellerJwt() {
        return jwt().jwt(j -> j.subject("teller1").claim("roles", List.of("ROLE_BANK_TELLER", "ROLE_KYC_OFFICER")))
                .authorities(
                        new SimpleGrantedAuthority("ROLE_BANK_TELLER"),
                        new SimpleGrantedAuthority("ROLE_KYC_OFFICER"));
    }

    private static SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor customerJwt(String customerId) {
        return jwt().jwt(j -> j.subject("cust-" + customerId)
                        .claim("customerId", customerId)
                        .claim("roles", List.of("ROLE_CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    @Test
    void fullAccountLifecycleShouldSucceedAndEnforceStandardErrorsAndRbac() throws Exception {
        String createPayload = """
                {
                  "accountType": "SAVINGS",
                  "fullName": "Priya Nair",
                  "email": "priya.nair@example.com",
                  "phone": "+919876543210",
                  "dateOfBirth": "1994-08-15",
                  "panNumber": "FGHIJ5678K",
                  "aadhaarNumber": "987654321098",
                  "address": "HSR Layout, Bengaluru",
                  "initialDeposit": 5000.00
                }
                """;

        // Unauthenticated call -> 401
        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_UNAUTHORIZED"));

        // Customer cannot open/verify accounts -> 403
        mockMvc.perform(post("/api/v1/accounts")
                        .with(customerJwt("CUST-OTHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        MvcResult createResult = mockMvc.perform(post("/api/v1/accounts")
                        .with(tellerJwt())
                        .header("X-Correlation-Id", "corr-e2e-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.accountType").value("SAVINGS"))
                .andExpect(jsonPath("$.data.maskedPan").value("FG*****78K"))
                .andExpect(jsonPath("$.data.maskedEmail").value("pr***@example.com"))
                .andReturn();

        JsonNode createdRoot = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String accountNumber = createdRoot.path("data").path("accountNumber").asText();
        String ownerCustomerId = createdRoot.path("data").path("customerId").asText();
        assertThat(accountNumber).startsWith("ACC");

        String kycPayload = """
                {
                  "email": "priya.nair@example.com",
                  "phone": "+919876543210",
                  "address": "Koramangala, Bengaluru",
                  "kycStatus": "VERIFIED"
                }
                """;
        // Customer CANNOT update KYC -> 403
        mockMvc.perform(put("/api/v1/accounts/{accountNumber}/kyc", accountNumber)
                        .with(customerJwt(ownerCustomerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(kycPayload))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        // KYC Officer / Teller CAN update KYC -> 200
        mockMvc.perform(put("/api/v1/accounts/{accountNumber}/kyc", accountNumber)
                        .with(tellerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(kycPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kycStatus").value("VERIFIED"));

        // Owning customer CAN credit own account -> 201
        String creditPayload = """
                {
                  "txnType": "CREDIT",
                  "amount": 2000.00,
                  "description": "Bonus deposit"
                }
                """;
        mockMvc.perform(post("/api/v1/accounts/{accountNumber}/transactions", accountNumber)
                        .with(customerJwt(ownerCustomerId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(creditPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.balanceAfter").value(7000.00));

        // Cross-customer access BLOCKED -> 403
        mockMvc.perform(get("/api/v1/accounts/{accountNumber}", accountNumber)
                        .with(customerJwt("CUST-INTRUDER-999")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ERR_FORBIDDEN"));

        mockMvc.perform(post("/api/v1/accounts/{accountNumber}/transactions", accountNumber)
                        .with(customerJwt("CUST-INTRUDER-999"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(creditPayload))
                .andExpect(status().isForbidden());

        // Debit exceeding minBalance -> 422 ERR_INSUFFICIENT_FUNDS
        String overdrawPayload = """
                {
                  "txnType": "DEBIT",
                  "amount": 6500.00,
                  "description": "Excessive withdrawal"
                }
                """;
        mockMvc.perform(post("/api/v1/accounts/{accountNumber}/transactions", accountNumber)
                        .with(customerJwt(ownerCustomerId))
                        .header("X-Correlation-Id", "corr-e2e-422")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overdrawPayload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("ERR_INSUFFICIENT_FUNDS"))
                .andExpect(jsonPath("$.correlationId").value("corr-e2e-422"))
                .andExpect(jsonPath("$.service").value("account-service"));

        // Owning customer GET summary + list scoped + service validation
        mockMvc.perform(get("/api/v1/accounts/{accountNumber}", accountNumber)
                        .with(customerJwt(ownerCustomerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recentTransactions").isArray());

        mockMvc.perform(get("/api/v1/accounts?page=0&size=10")
                        .with(customerJwt(ownerCustomerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        mockMvc.perform(get("/api/v1/accounts/{accountNumber}/validation", accountNumber)
                        .with(jwt().jwt(j -> j.subject("loan-service-client").claim("roles", List.of("ROLE_SERVICE")))
                                .authorities(new SimpleGrantedAuthority("ROLE_SERVICE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligibleForLoan").value(true))
                .andExpect(jsonPath("$.data.eligibleForCard").value(true));

        // Mark DORMANT then reactivate by Teller -> 200
        mockMvc.perform(patch("/api/v1/accounts/{accountNumber}/dormancy", accountNumber)
                        .with(tellerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"DORMANT\",\"reason\":\"Inactivity\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DORMANT"));

        mockMvc.perform(patch("/api/v1/accounts/{accountNumber}/dormancy", accountNumber)
                        .with(tellerJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"ACTIVE\",\"reason\":\"Customer verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mockMvc.perform(post("/api/v1/accounts/dormancy/sweep?inactiveDays=180")
                        .with(tellerJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inactiveDaysThreshold").value(180));
    }

    @Test
    void errorResponsesMustIncludeAllEightStandardKeys() throws Exception {
        mockMvc.perform(get("/api/v1/accounts/ACC999999999999")
                        .with(tellerJwt())
                        .header("X-Correlation-Id", "corr-404-check"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_NOT_FOUND"))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.service").value("account-service"))
                .andExpect(jsonPath("$.path").value("/api/v1/accounts/ACC999999999999"))
                .andExpect(jsonPath("$.correlationId").value("corr-404-check"));

        String invalidRequest = """
                {
                  "accountType": "SAVINGS",
                  "fullName": "A",
                  "email": "not-an-email",
                  "phone": "123",
                  "dateOfBirth": "2050-01-01",
                  "panNumber": "BADPAN",
                  "aadhaarNumber": "123",
                  "address": "Hi",
                  "initialDeposit": -10
                }
                """;
        mockMvc.perform(post("/api/v1/accounts")
                        .with(tellerJwt())
                        .header("X-Correlation-Id", "corr-400-check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.service").value("account-service"))
                .andExpect(jsonPath("$.path").value("/api/v1/accounts"))
                .andExpect(jsonPath("$.correlationId").value("corr-400-check"))
                .andExpect(jsonPath("$.validationErrors").isArray());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("account-service API"));
    }
}
