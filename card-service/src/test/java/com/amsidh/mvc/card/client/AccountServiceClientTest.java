package com.amsidh.mvc.card.client;

import com.amsidh.mvc.card.dto.AccountValidationDto;
import com.amsidh.mvc.card.exception.ExternalServiceException;
import com.amsidh.mvc.card.exception.ResourceNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AccountServiceClientTest {

    private MockRestServiceServer server;
    private AccountServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AccountServiceClient(builder.build());
        ReflectionTestUtils.setField(client, "accountServiceBaseUrl", "http://localhost:8081");
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void validateAccount_propagatesCorrelationIdAndParsesDto() {
        MDC.put("correlationId", "corr-client-123");
        String body = """
                {
                  "timestamp": "2026-12-15T12:00:00Z",
                  "status": 200,
                  "message": "OK",
                  "data": {
                    "accountNumber": "ACC100001",
                    "customerId": "CUST-101",
                    "accountType": "SAVINGS",
                    "status": "ACTIVE",
                    "kycStatus": "VERIFIED",
                    "balance": 50000.00,
                    "overdraftLimit": 0.00,
                    "eligibleForCard": true
                  }
                }
                """;
        server.expect(requestTo("http://localhost:8081/api/v1/accounts/ACC100001/validation"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Correlation-Id", "corr-client-123"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        AccountValidationDto dto = client.validateAccount("ACC100001");

        assertThat(dto.eligibleForCard()).isTrue();
        assertThat(dto.customerId()).isEqualTo("CUST-101");
        assertThat(dto.balance()).isEqualByComparingTo("50000.00");
        server.verify();
    }

    @Test
    void validateAccount_maps404ToResourceNotFound() {
        server.expect(requestTo("http://localhost:8081/api/v1/accounts/ACC404/validation"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.validateAccount("ACC404"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void validateAccount_maps5xxToExternalServiceException() {
        server.expect(requestTo("http://localhost:8081/api/v1/accounts/ACC503/validation"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.validateAccount("ACC503"))
                .isInstanceOf(ExternalServiceException.class);
    }
}
