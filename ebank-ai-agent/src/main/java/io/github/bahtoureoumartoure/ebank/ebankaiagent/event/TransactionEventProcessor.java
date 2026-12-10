package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

// Déduplique les événements de transaction par eventId dans un cache borné thread-safe.
@Service
public class TransactionEventProcessor {
  private static final Logger LOGGER = LoggerFactory.getLogger(TransactionEventProcessor.class);
  private static final int DEFAULT_MAX_PROCESSED_IDS = 10_000;
  private static final int MAX_RECENT_NOTIFICATIONS = 200;

  private final TransactionNotificationSink notificationSink;
  private final int maxProcessedIds;
  private final Object dedupLock = new Object();
  private final Set<String> seenEventIds = ConcurrentHashMap.newKeySet();
  private final ConcurrentLinkedDeque<String> evictionQueue = new ConcurrentLinkedDeque<>();
  private final ConcurrentLinkedDeque<TransactionNotification> recentNotifications =
      new ConcurrentLinkedDeque<>();
  private final AtomicLong processedCount = new AtomicLong();
  private final AtomicLong duplicateCount = new AtomicLong();
  private final AtomicLong ignoredCount = new AtomicLong();

  @Autowired
  public TransactionEventProcessor(TransactionNotificationSink notificationSink) {
    this(notificationSink, DEFAULT_MAX_PROCESSED_IDS);
  }

  TransactionEventProcessor(TransactionNotificationSink notificationSink, int maxProcessedIds) {
    if (maxProcessedIds <= 0) {
      throw new IllegalArgumentException("maxProcessedIds must be positive");
    }
    this.notificationSink = notificationSink;
    this.maxProcessedIds = maxProcessedIds;
  }

  public boolean process(TransactionCreatedEvent event) {
    if (!isValid(event)) {
      ignoredCount.incrementAndGet();
      LOGGER.warn(
          "Ignoring invalid or unsupported transaction event eventId={} schemaVersion={}",
          event != null ? sanitizeForLog(event.eventId()) : "null",
          event != null ? event.schemaVersion() : -1);
      return false;
    }

    String eventId = event.eventId().trim();
    synchronized (dedupLock) {
      if (seenEventIds.contains(eventId)) {
        duplicateCount.incrementAndGet();
        LOGGER.info(
            "Skipping duplicate transaction event eventId={} accountId={}",
            sanitizeForLog(eventId),
            sanitizeForLog(event.accountId()));
        return false;
      }
      while (seenEventIds.size() >= maxProcessedIds) {
        String oldest = evictionQueue.pollFirst();
        if (oldest == null) {
          break;
        }
        seenEventIds.remove(oldest);
      }
      seenEventIds.add(eventId);
      evictionQueue.addLast(eventId);
    }

    String message = formatNotificationMessage(event);
    boolean discordNotified = deliverSafely(event, message);
    TransactionNotification notification =
        new TransactionNotification(
            eventId,
            event.accountId(),
            event.customerId(),
            event.transactionType(),
            event.amount(),
            event.currency(),
            event.balanceAfter(),
            event.actorId(),
            event.occurredAt(),
            discordNotified,
            Instant.now());
    appendRecent(notification);
    processedCount.incrementAndGet();

    LOGGER.info(
        "Processed transaction event eventId={} accountId={} type={} amount={} {} discordNotified={}",
        sanitizeForLog(eventId),
        sanitizeForLog(event.accountId()),
        sanitizeForLog(event.transactionType()),
        event.amount(),
        sanitizeForLog(event.currency()),
        discordNotified);
    return true;
  }

  public long processedCount() {
    return processedCount.get();
  }

  public long duplicateCount() {
    return duplicateCount.get();
  }

  public long ignoredCount() {
    return ignoredCount.get();
  }

  public List<TransactionNotification> recentNotifications() {
    return List.copyOf(recentNotifications);
  }

  private boolean deliverSafely(TransactionCreatedEvent event, String message) {
    if (notificationSink == null) {
      return false;
    }
    try {
      return notificationSink.notifyUser(event, message);
    } catch (RuntimeException ex) {
      LOGGER.warn(
          "Notification sink failed for eventId={} reason={}",
          sanitizeForLog(event.eventId()),
          sanitizeForLog(ex.getMessage()));
      return false;
    }
  }

  private void appendRecent(TransactionNotification notification) {
    recentNotifications.addFirst(notification);
    while (recentNotifications.size() > MAX_RECENT_NOTIFICATIONS) {
      recentNotifications.pollLast();
    }
  }

  private static boolean isValid(TransactionCreatedEvent event) {
    return event != null
        && event.schemaVersion() == TransactionCreatedEvent.SUPPORTED_SCHEMA_VERSION
        && event.eventId() != null
        && !event.eventId().isBlank()
        && event.accountId() != null
        && !event.accountId().isBlank()
        && event.amount() != null;
  }

  private static String formatNotificationMessage(TransactionCreatedEvent event) {
    String currency = event.currency() != null ? event.currency() : "MAD";
    String type = event.transactionType() != null ? event.transactionType() : "OPERATION";
    String balance = event.balanceAfter() != null ? event.balanceAfter().toPlainString() : "?";
    return String.format(
        "BDC Ebank : opération %s de %s %s sur le compte %s (nouveau solde : %s %s).",
        type, event.amount().toPlainString(), currency, event.accountId(), balance, currency);
  }

  private static String sanitizeForLog(String value) {
    return value == null ? "unknown" : value.replaceAll("[\\r\\n\\t]", "_");
  }
}
