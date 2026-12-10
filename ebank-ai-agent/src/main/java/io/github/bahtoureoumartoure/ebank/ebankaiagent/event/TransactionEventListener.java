package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

// Écoute ebank.transactions et isole les messages JSON corrompus sans bloquer la partition.
@Component
@ConditionalOnProperty(name = "ebank.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class TransactionEventListener {
  private static final Logger LOGGER = LoggerFactory.getLogger(TransactionEventListener.class);

  private final JsonMapper jsonMapper;
  private final TransactionEventProcessor processor;

  public TransactionEventListener(JsonMapper jsonMapper, TransactionEventProcessor processor) {
    this.jsonMapper = jsonMapper;
    this.processor = processor;
  }

  @KafkaListener(
      topics = "${ebank.kafka.topics.transactions:ebank.transactions}",
      groupId = "${spring.kafka.consumer.group-id:ebank-ai-agent}",
      autoStartup = "${spring.kafka.listener.auto-startup:true}")
  public void onMessage(ConsumerRecord<String, String> record) {
    if (record == null || record.value() == null || record.value().isBlank()) {
      LOGGER.warn("Ignoring empty Kafka record on transactions topic");
      return;
    }
    try {
      TransactionCreatedEvent event =
          jsonMapper.readValue(record.value(), TransactionCreatedEvent.class);
      processor.process(event);
    } catch (JacksonException ex) {
      LOGGER.warn(
          "Skipping malformed TransactionCreatedEvent JSON at partition={} offset={} reason={}",
          record.partition(),
          record.offset(),
          sanitizeForLog(ex.getMessage()));
    }
  }

  private static String sanitizeForLog(String value) {
    return value == null ? "unknown" : value.replaceAll("[\\r\\n\\t]", "_");
  }
}
