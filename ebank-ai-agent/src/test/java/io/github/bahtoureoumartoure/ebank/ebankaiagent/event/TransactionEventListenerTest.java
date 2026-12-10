package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TransactionEventListenerTest {

  @Test
  void parsesVersionedJsonWithUnknownFieldsAndSkipsMalformedPoisonPills() {
    TransactionEventProcessor processor = new TransactionEventProcessor((event, msg) -> false, 100);
    TransactionEventListener listener =
        new TransactionEventListener(JsonMapper.builder().build(), processor);

    String validPayload =
        """
        {
          "eventId": "evt-json-1",
          "schemaVersion": 1,
          "transactionId": 55,
          "accountId": "acc-55",
          "customerId": 5,
          "transactionType": "DEBIT",
          "amount": 42.50,
          "currency": "MAD",
          "balanceAfter": 157.50,
          "actorId": "sub-55",
          "occurredAt": "2026-12-10T12:30:00Z",
          "futureField": "ignored"
        }
        """;

    listener.onMessage(new ConsumerRecord<>("ebank.transactions", 0, 0L, "acc-55", validPayload));
    assertEquals(1, processor.processedCount());
    assertEquals(new BigDecimal("42.50"), processor.recentNotifications().getFirst().amount());

    assertDoesNotThrow(() ->
        listener.onMessage(
            new ConsumerRecord<>("ebank.transactions", 0, 1L, "acc-bad", "{not-valid-json")));
    assertDoesNotThrow(() ->
        listener.onMessage(new ConsumerRecord<>("ebank.transactions", 0, 2L, "acc-empty", " ")));
    assertEquals(1, processor.processedCount());
  }
}
