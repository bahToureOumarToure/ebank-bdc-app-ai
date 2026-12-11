package io.github.bahtoureoumartoure.ebank.event;

import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

// Publie sur Kafka après commit SQL pour garantir l'absence d'événement fantôme en cas de rollback.
@Component
@ConditionalOnProperty(name = "ebank.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class TransactionEventKafkaPublisher {
  private static final Logger LOGGER =
      LoggerFactory.getLogger(TransactionEventKafkaPublisher.class);

  private final KafkaTemplate<String, String> kafkaTemplate;
  private final JsonMapper jsonMapper;
  private final String transactionsTopic;
  private final Executor publishExecutor;
  private final ExecutorService ownedExecutor;

  @Autowired
  public TransactionEventKafkaPublisher(
      KafkaTemplate<String, String> kafkaTemplate,
      JsonMapper jsonMapper,
      @Value("${ebank.kafka.topics.transactions:ebank.transactions}") String transactionsTopic) {
    this(kafkaTemplate, jsonMapper, transactionsTopic, createDaemonExecutor(), true);
  }

  TransactionEventKafkaPublisher(
      KafkaTemplate<String, String> kafkaTemplate,
      JsonMapper jsonMapper,
      String transactionsTopic,
      Executor publishExecutor) {
    this(kafkaTemplate, jsonMapper, transactionsTopic, publishExecutor, false);
  }

  private TransactionEventKafkaPublisher(
      KafkaTemplate<String, String> kafkaTemplate,
      JsonMapper jsonMapper,
      String transactionsTopic,
      Executor publishExecutor,
      boolean manageExecutorLifecycle) {
    this.kafkaTemplate = kafkaTemplate;
    this.jsonMapper = jsonMapper;
    this.transactionsTopic = transactionsTopic;
    this.publishExecutor = publishExecutor;
    this.ownedExecutor =
        manageExecutorLifecycle && publishExecutor instanceof ExecutorService service
            ? service
            : null;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
  public void onTransactionCreated(TransactionCreatedEvent event) {
    if (event == null) {
      return;
    }
    publishExecutor.execute(() -> sendSafely(event));
  }

  @PreDestroy
  void shutdownExecutor() {
    if (ownedExecutor != null) {
      ownedExecutor.shutdown();
    }
  }

  private void sendSafely(TransactionCreatedEvent event) {
    try {
      String payload = jsonMapper.writeValueAsString(event);
      // Utilise accountId comme clé de partitionnement pour conserver l'ordre par compte.
      ProducerRecord<String, String> record =
          new ProducerRecord<>(transactionsTopic, event.accountId(), payload);
      record.headers().add("event-id", event.eventId().getBytes(StandardCharsets.UTF_8));
      record
          .headers()
          .add("event-type", "TransactionCreatedEvent".getBytes(StandardCharsets.UTF_8));
      record
          .headers()
          .add(
              "schema-version",
              String.valueOf(event.schemaVersion()).getBytes(StandardCharsets.UTF_8));

      CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(record);
      future.whenComplete((result, failure) -> {
        if (failure != null) {
          LOGGER.warn(
              "Failed to publish transaction event eventId={} accountId={} reason={}",
              sanitizeForLog(event.eventId()),
              sanitizeForLog(event.accountId()),
              sanitizeForLog(failure.getMessage()));
          return;
        }
        LOGGER.info(
            "Published transaction event eventId={} topic={} partition={} offset={}",
            sanitizeForLog(event.eventId()),
            sanitizeForLog(transactionsTopic),
            result != null && result.getRecordMetadata() != null
                ? result.getRecordMetadata().partition()
                : -1,
            result != null && result.getRecordMetadata() != null
                ? result.getRecordMetadata().offset()
                : -1L);
      });
    } catch (RuntimeException ex) {
      // Ne fait jamais échouer une opération bancaire déjà validée si le broker Kafka est absent.
      LOGGER.warn(
          "Could not dispatch transaction event eventId={} accountId={} reason={}",
          sanitizeForLog(event.eventId()),
          sanitizeForLog(event.accountId()),
          sanitizeForLog(ex.getMessage()));
    }
  }

  private static ExecutorService createDaemonExecutor() {
    return Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "ebank-kafka-publisher");
      thread.setDaemon(true);
      return thread;
    });
  }

  private static String sanitizeForLog(String value) {
    return value == null ? "unknown" : value.replaceAll("[\\r\\n\\t]", "_");
  }
}
