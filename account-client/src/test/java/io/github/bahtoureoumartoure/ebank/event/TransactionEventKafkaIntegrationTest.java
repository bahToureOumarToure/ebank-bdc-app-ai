package io.github.bahtoureoumartoure.ebank.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
    properties = {
      "ebank.kafka.enabled=true",
      "ebank.seed.enabled=false",
      "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}"
    })
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = "ebank.transactions")
@DirtiesContext
class TransactionEventKafkaIntegrationTest {
  @Autowired private EBankService ebankService;
  @Autowired private EmbeddedKafkaBroker embeddedKafka;
  @Autowired private JsonMapper jsonMapper;

  @Test
  void publishesTransactionCreatedEventsAfterCommitAndSkipsRolledBackOperations() {
    Map<String, Object> consumerProps =
        Map.of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
            embeddedKafka.getBrokersAsString(),
            ConsumerConfig.GROUP_ID_CONFIG,
            "account-it-verifier",
            ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
            true,
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
            "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
            StringDeserializer.class,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
            StringDeserializer.class);

    try (Consumer<String, String> consumer =
        new DefaultKafkaConsumerFactory<String, String>(consumerProps).createConsumer()) {
      embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ebank.transactions");

      Account source =
          ebankService.saveNewAccount(
              new BigDecimal("100.00"), AccountType.CURRENT_ACCOUNT, "MAD", 11L);
      Account destination =
          ebankService.saveNewAccount(
              new BigDecimal("20.00"), AccountType.SAVING_ACCOUNT, "MAD", 12L);

      ebankService.credit(source.getId(), new BigDecimal("50.00"), "sub-actor-1");
      ebankService.debit(source.getId(), new BigDecimal("10.00"), "sub-actor-1");
      ebankService.transferOwnedAccount(
          source.getId(), destination.getId(), new BigDecimal("25.00"), 11L, "sub-actor-1");

      assertThrows(
          InsufficientBalanceException.class,
          () -> ebankService.debit(source.getId(), new BigDecimal("5000.00"), "sub-actor-1"));

      List<ConsumerRecord<String, String>> collected = collectRecords(consumer, 4);
      assertEquals(4, collected.size());

      List<TransactionCreatedEvent> events = new ArrayList<>();
      for (ConsumerRecord<String, String> record : collected) {
        assertNotNull(record.key());
        assertEquals(
            "TransactionCreatedEvent",
            new String(record.headers().lastHeader("event-type").value(), StandardCharsets.UTF_8));
        assertEquals(
            "1",
            new String(
                record.headers().lastHeader("schema-version").value(), StandardCharsets.UTF_8));
        TransactionCreatedEvent parsed =
            jsonMapper.readValue(record.value(), TransactionCreatedEvent.class);
        assertEquals(record.key(), parsed.accountId());
        events.add(parsed);
      }

      assertTrue(events.stream().anyMatch(e -> e.transactionType().equals("CREDIT")));
      assertTrue(events.stream().anyMatch(e -> e.transactionType().equals("DEBIT")));
      assertEquals(
          0,
          events.stream()
              .filter(e -> e.amount().compareTo(new BigDecimal("5000.00")) == 0)
              .count());
    }
  }

  private List<ConsumerRecord<String, String>> collectRecords(
      Consumer<String, String> consumer, int expectedCount) {
    List<ConsumerRecord<String, String>> results = new ArrayList<>();
    long deadline = System.currentTimeMillis() + 10_000L;
    while (results.size() < expectedCount && System.currentTimeMillis() < deadline) {
      ConsumerRecords<String, String> batch =
          KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(1));
      batch.forEach(results::add);
    }
    return results;
  }
}
