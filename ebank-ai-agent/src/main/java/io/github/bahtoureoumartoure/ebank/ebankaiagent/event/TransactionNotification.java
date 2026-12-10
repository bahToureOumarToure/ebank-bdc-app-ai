package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

import java.math.BigDecimal;
import java.time.Instant;

// Résumé conservé en mémoire après traitement idempotent d'un événement de transaction.
public record TransactionNotification(
    String eventId,
    String accountId,
    Long customerId,
    String transactionType,
    BigDecimal amount,
    String currency,
    BigDecimal balanceAfter,
    String actorId,
    Instant occurredAt,
    boolean discordNotified,
    Instant processedAt) {}
