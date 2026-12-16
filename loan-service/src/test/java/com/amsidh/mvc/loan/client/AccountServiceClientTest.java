package com.amsidh.mvc.loan.client;

import com.amsidh.mvc.loan.dto.AccountValidationDto;
import com.amsidh.mvc.loan.exception.BusinessValidationException;
import com.amsidh.mvc.loan.exception.ExternalServiceException;
import com.amsidh.mvc.loan.filter.TraceabilityMdcFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

    private MockRestServiceServer mockServer;
    private AccountServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:8081")
                .requestInterceptor((request, body, execution) -> {
                    String corrId = MDC.get("correlationId");
                    if (corrId != null) {
                        request.getHeaders().add(TraceabilityMdcFilter.CORRELATION_HEADER, corrId);
                    }
                    return execution.execute(request, body);
                });
        mockServer = MockRestServiceServer.bindTo(builder).build();
        client = new AccountServiceClient(builder.build());
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void validateAccountShouldPropagateCorrelationIdAndParsePayload() {
        MDC.put("correlationId", "corr-loan-8082");
        String body = """
                {
                  "status": 200,
                  "message": "Account validated",
                  "data": {
                    "accountNumber": "ACC-9001",
                    "customerId": "CUST-9001",
                    "accountType": "SAVINGS",
                    "status": "ACTIVE",
                    "kycStatus": "VERIFIED",
                    "eligibleForLoan": true,
                    "balance": 50000.00
                  }
                }
                """;

        mockServer.expect(requestTo("http://localhost:8081/api/v1/accounts/ACC-9001/validation"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(TraceabilityMdcFilter.CORRELATION_HEADER, "corr-loan-8082"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        AccountValidationDto result = client.validateAccount("ACC-9001");

        assertThat(result.accountNumber()).isEqualTo("ACC-9001");
        assertThat(result.eligibleForLoan()).isTrue();
        mockServer.verify();
    }

    @Test
    void validateAccountShouldThrowBusinessValidationOn404() {
        mockServer.expect(requestTo("http://localhost:8081/api/v1/accounts/ACC-404/validation"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.validateAccount("ACC-404"))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void validateAccountShouldThrowExternalServiceExceptionOn503() {
        mockServer.expect(requestTo("http://localhost:8081/api/v1/accounts/ACC-503/validation"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.validateAccount("ACC-503"))
                .isInstanceOf(ExternalServiceException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }
}
