package com.amsidh.mvc.account.messaging;

import com.amsidh.mvc.account.entity.AccountStatus;
import com.amsidh.mvc.account.entity.AccountType;
import com.amsidh.mvc.account.entity.BankAccount;
import com.amsidh.mvc.account.entity.CustomerKyc;
import com.amsidh.mvc.account.entity.KycStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountEventProducerTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private AccountEventProducer producer;

    @BeforeEach
    void setUp() {
        producer = new AccountEventProducer(kafkaTemplate, new ObjectMapper().findAndRegisterModules());
        ReflectionTestUtils.setField(producer, "accountEventsTopic", "account.events.v1");
    }

    @Test
    @SuppressWarnings("unchecked")
    void publishAccountEventShouldSerializeJsonAndAttachCorrelationHeader() {
        MDC.put("correlationId", "corr-prod-1");
        try {
            BankAccount account = sampleAccount();
            RecordMetadata metadata = new RecordMetadata(new TopicPartition("account.events.v1", 0), 0, 1, 0, 0, 0);
            SendResult<String, String> sendResult = new SendResult<>(null, metadata);
            when(kafkaTemplate.send(any(ProducerRecord.class)))
                    .thenReturn(CompletableFuture.completedFuture(sendResult));

            producer.publishAccountEvent("ACCOUNT_CREATED", account);

            ArgumentCaptor<ProducerRecord<String, String>> captor = ArgumentCaptor.forClass(ProducerRecord.class);
            verify(kafkaTemplate).send(captor.capture());
            ProducerRecord<String, String> record = captor.getValue();
            assertThat(record.topic()).isEqualTo("account.events.v1");
            assertThat(record.key()).isEqualTo("ACC100000000001");
            assertThat(record.value()).contains("\"eventType\":\"ACCOUNT_CREATED\"");
            assertThat(record.headers().lastHeader("X-Correlation-Id")).isNotNull();
        } finally {
            MDC.clear();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void publishAccountEventShouldHandleBrokerFailureGracefully() {
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("Broker down")));
        assertThatCode(() -> producer.publishAccountEvent("KYC_UPDATED", sampleAccount()))
                .doesNotThrowAnyException();
    }

    private BankAccount sampleAccount() {
        BankAccount account = BankAccount.builder()
                .accountNumber("ACC100000000001")
                .accountType(AccountType.SAVINGS)
                .status(AccountStatus.ACTIVE)
                .balance(new BigDecimal("1000.00"))
                .build();
        account.attachKyc(CustomerKyc.builder()
                .customerId("CUST-1")
                .kycStatus(KycStatus.VERIFIED)
                .build());
        return account;
    }
}
