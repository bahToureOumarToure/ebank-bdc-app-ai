package io.github.bahtoureoumartoure.ebank.event;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

// Provisionne le topic ebank.transactions avec 3 partitions au démarrage lorsque Kafka est actif.
@Configuration
@ConditionalOnProperty(name = "ebank.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class KafkaTopicConfiguration {

  @Bean
  NewTopic transactionsTopic(
      @Value("${ebank.kafka.topics.transactions:ebank.transactions}") String topicName) {
    return TopicBuilder.name(topicName).partitions(3).replicas(1).build();
  }
}
