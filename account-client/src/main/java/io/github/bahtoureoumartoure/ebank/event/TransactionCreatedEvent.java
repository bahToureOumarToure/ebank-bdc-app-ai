package io.github.bahtoureoumartoure.ebank.event;

import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// Événement métier versionné émis après validation SQL d'un crédit ou d'un débit.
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

  public static final int CURRENT_SCHEMA_VERSION = 1;

  public static TransactionCreatedEvent from(
      AccountTransaction transaction, Account account, String actorId) {
    String normalizedActor = (actorId == null || actorId.isBlank()) ? "system" : actorId;
    return new TransactionCreatedEvent(
        UUID.randomUUID().toString(),
        CURRENT_SCHEMA_VERSION,
        transaction.getId(),
        account.getId(),
        account.getCustomerId(),
        transaction.getType().name(),
        transaction.getAmount(),
        account.getCurrency(),
        account.getBalance(),
        normalizedActor,
        Instant.now());
  }
}
