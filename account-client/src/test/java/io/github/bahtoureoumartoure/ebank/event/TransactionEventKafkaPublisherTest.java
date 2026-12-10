package io.github.bahtoureoumartoure.ebank.event;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.json.JsonMapper;

class TransactionEventKafkaPublisherTest {

  @Test
  @SuppressWarnings("unchecked")
  void serializesEventWithAccountKeyAndVersionHeaders() {
    KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
    JsonMapper jsonMapper = JsonMapper.builder().build();
    TransactionEventKafkaPublisher publisher =
        new TransactionEventKafkaPublisher(
            kafkaTemplate, jsonMapper, "ebank.transactions", Runnable::run);

    ProducerRecord<String, String> dummy =
        new ProducerRecord<>("ebank.transactions", "acc-1", "{}");
    RecordMetadata metadata =
        new RecordMetadata(new TopicPartition("ebank.transactions", 0), 0L, 4, 0L, 0, 0);
    when(kafkaTemplate.send(any(ProducerRecord.class)))
        .thenReturn(CompletableFuture.completedFuture(new SendResult<>(dummy, metadata)));

    TransactionCreatedEvent event =
        new TransactionCreatedEvent(
            "evt-100",
            1,
            42L,
            "acc-1",
            7L,
            "CREDIT",
            new BigDecimal("150.00"),
            "MAD",
            new BigDecimal("450.00"),
            "sub-user-7",
            Instant.parse("2026-12-10T12:00:00Z"));

    publisher.onTransactionCreated(event);

    ArgumentCaptor<ProducerRecord<String, String>> captor =
        ArgumentCaptor.forClass(ProducerRecord.class);
    verify(kafkaTemplate).send(captor.capture());

    ProducerRecord<String, String> sent = captor.getValue();
    assertEquals("ebank.transactions", sent.topic());
    assertEquals("acc-1", sent.key());
    assertEquals(
        "evt-100",
        new String(sent.headers().lastHeader("event-id").value(), StandardCharsets.UTF_8));
    assertEquals(
        "TransactionCreatedEvent",
        new String(sent.headers().lastHeader("event-type").value(), StandardCharsets.UTF_8));
    assertEquals(
        "1",
        new String(sent.headers().lastHeader("schema-version").value(), StandardCharsets.UTF_8));

    TransactionCreatedEvent deserialized =
        jsonMapper.readValue(sent.value(), TransactionCreatedEvent.class);
    assertEquals("evt-100", deserialized.eventId());
    assertEquals(1, deserialized.schemaVersion());
    assertEquals(new BigDecimal("150.00"), deserialized.amount());
    assertEquals("acc-1", deserialized.accountId());
  }

  @Test
  @SuppressWarnings("unchecked")
  void swallowsKafkaSendFailureWithoutBreakingCommittedOperation() {
    KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
    TransactionEventKafkaPublisher publisher =
        new TransactionEventKafkaPublisher(
            kafkaTemplate, JsonMapper.builder().build(), "ebank.transactions", Runnable::run);

    CompletableFuture<SendResult<String, String>> failed = new CompletableFuture<>();
    failed.completeExceptionally(new RuntimeException("Broker offline"));
    when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(failed);

    TransactionCreatedEvent event =
        new TransactionCreatedEvent(
            "evt-err",
            1,
            99L,
            "acc-2",
            8L,
            "DEBIT",
            new BigDecimal("25.00"),
            "MAD",
            new BigDecimal("75.00"),
            "sub-user-8",
            Instant.now());

    assertDoesNotThrow(() -> publisher.onTransactionCreated(event));
    assertDoesNotThrow(() -> publisher.onTransactionCreated(null));
  }
}
