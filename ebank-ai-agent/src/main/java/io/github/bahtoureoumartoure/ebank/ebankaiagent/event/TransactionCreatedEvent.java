package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.Instant;

// Contrat JSON versionné consommé depuis le topic ebank.transactions.
@JsonIgnoreProperties(ignoreUnknown = true)
public record TransactionCreatedEvent(
    String eventId,
    int schemaVersion,
    Long transactionId,
    String accountId,
    Long customerId,
    String transactionType,
    BigDecimal amount,
    String currency,
    BigDecimal balanceAfter,
    String actorId,
    Instant occurredAt) {

  public static final int SUPPORTED_SCHEMA_VERSION = 1;
}
