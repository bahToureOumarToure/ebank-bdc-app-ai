package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
    properties = {
      "ebank.kafka.enabled=true",
      "spring.kafka.listener.auto-startup=true",
      "spring.kafka.consumer.auto-offset-reset=earliest",
      "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}"
    })
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = "ebank.transactions")
@Import(TransactionEventKafkaIntegrationTest.EmptyToolConfiguration.class)
@DirtiesContext
class TransactionEventKafkaIntegrationTest {
  // Evite tout appel au LLM distant et aux serveurs MCP dans le contexte complet Spring Boot.
  @MockitoBean private ChatModel chatModel;

  @TestConfiguration
  static class EmptyToolConfiguration {
    @Bean
    ToolCallbackProvider toolCallbackProvider() {
      return () -> new ToolCallback[0];
    }
  }

  @Autowired private EmbeddedKafkaBroker embeddedKafka;
  @Autowired private KafkaListenerEndpointRegistry listenerRegistry;
  @Autowired private TransactionEventProcessor processor;
  @Autowired private JsonMapper jsonMapper;

  @Test
  void consumesEventsFromEmbeddedKafkaAndDeduplicatesDuplicateDeliveries()
      throws InterruptedException {
    for (MessageListenerContainer container : listenerRegistry.getListenerContainers()) {
      ContainerTestUtils.waitForAssignment(container, embeddedKafka.getPartitionsPerTopic());
    }

    DefaultKafkaProducerFactory<String, String> producerFactory =
        new DefaultKafkaProducerFactory<>(
            Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                embeddedKafka.getBrokersAsString(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                StringSerializer.class));

    try {
      KafkaTemplate<String, String> template = new KafkaTemplate<>(producerFactory);
      String payloadOne =
          jsonMapper.writeValueAsString(
              new TransactionCreatedEvent(
                  "evt-it-1",
                  1,
                  101L,
                  "acc-it-1",
                  7L,
                  "CREDIT",
                  new BigDecimal("250.00"),
                  "MAD",
                  new BigDecimal("1250.00"),
                  "sub-it-7",
                  Instant.parse("2026-12-10T14:00:00Z")));
      String payloadTwo =
          jsonMapper.writeValueAsString(
              new TransactionCreatedEvent(
                  "evt-it-2",
                  1,
                  102L,
                  "acc-it-1",
                  7L,
                  "DEBIT",
                  new BigDecimal("50.00"),
                  "MAD",
                  new BigDecimal("1200.00"),
                  "sub-it-7",
                  Instant.parse("2026-12-10T14:01:00Z")));

      // Envoie evt-it-1 deux fois puis evt-it-2 (sentinelle) et un JSON malformé.
      template.send("ebank.transactions", "acc-it-1", payloadOne);
      template.send("ebank.transactions", "acc-it-1", payloadOne);
      template.send("ebank.transactions", "acc-it-1", "{corrupted-json");
      template.send("ebank.transactions", "acc-it-1", payloadTwo);
      template.flush();

      long deadline = System.currentTimeMillis() + 10_000L;
      while (processor.processedCount() < 2 && System.currentTimeMillis() < deadline) {
        Thread.sleep(50L);
      }

      assertEquals(2L, processor.processedCount());
      assertTrue(processor.duplicateCount() >= 1L);
      assertEquals(2, processor.recentNotifications().size());
    } finally {
      producerFactory.destroy();
    }
  }
}
