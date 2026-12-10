package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.bahtoureoumartoure.ebank.ebankaiagent.discord.DiscordBotRunner;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.discord.DiscordIdentityLinkService;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.discord.DiscordLinkCodeResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.requests.restaction.CacheRestAction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class TransactionEventProcessorTest {

  @Test
  void deduplicatesRepeatedEventIdsAndEvictsOldestWhenBoundedCacheFills() {
    TransactionNotificationSink sink = mock(TransactionNotificationSink.class);
    when(sink.notifyUser(any(), any())).thenReturn(true);

    TransactionEventProcessor processor = new TransactionEventProcessor(sink, 2);

    TransactionCreatedEvent evt1 = event("evt-1", 1, "acc-1");
    TransactionCreatedEvent evt2 = event("evt-2", 1, "acc-2");
    TransactionCreatedEvent evt3 = event("evt-3", 1, "acc-3");

    assertTrue(processor.process(evt1));
    assertFalse(processor.process(evt1));
    assertTrue(processor.process(evt2));
    assertTrue(processor.process(evt3));

    assertEquals(3, processor.processedCount());
    assertEquals(1, processor.duplicateCount());
    verify(sink, times(3)).notifyUser(any(), any());
    assertEquals(3, processor.recentNotifications().size());
    assertTrue(processor.recentNotifications().getFirst().discordNotified());

    // evt-1 a été évincé lorsque le cache borné à 2 éléments a accepté evt-3.
    assertTrue(processor.process(evt1));
    assertEquals(4, processor.processedCount());
  }

  @Test
  void ignoresInvalidEventsAndIsolatesNotificationSinkFailures() {
    TransactionNotificationSink failingSink =
        (evt, message) -> {
          throw new IllegalStateException("Discord unavailable");
        };
    TransactionEventProcessor processor = new TransactionEventProcessor(failingSink, 10);

    assertFalse(processor.process(null));
    assertFalse(processor.process(event("   ", 1, "acc-1")));
    assertFalse(processor.process(event("evt-v2", 2, "acc-1")));
    assertFalse(
        processor.process(
            new TransactionCreatedEvent(
                "evt-no-amt", 1, 1L, "acc-1", 7L, "CREDIT", null, "MAD", null, "sub-1", null)));
    assertEquals(4, processor.ignoredCount());

    assertTrue(processor.process(event("evt-ok", 1, "acc-1")));
    assertEquals(1, processor.processedCount());
    assertFalse(processor.recentNotifications().getFirst().discordNotified());
  }

  @Test
  @SuppressWarnings("unchecked")
  void discordSinkNotifiesLinkedUserWhenJdaIsRunning() {
    DiscordIdentityLinkService linkService = new DiscordIdentityLinkService();
    DiscordLinkCodeResponse code = linkService.generateOneTimeCode("sub-77");
    linkService.redeemCode("discord-user-77", code.code());

    DiscordBotRunner runner = mock(DiscordBotRunner.class);
    ObjectProvider<DiscordBotRunner> provider = mock(ObjectProvider.class);
    when(provider.getIfAvailable()).thenReturn(runner);

    JDA jda = mock(JDA.class);
    CacheRestAction<User> retrieveAction = mock(CacheRestAction.class);
    when(runner.currentJda()).thenReturn(Optional.of(jda));
    when(jda.retrieveUserById("discord-user-77")).thenReturn(retrieveAction);

    DiscordTransactionNotificationSink discordSink =
        new DiscordTransactionNotificationSink(linkService, provider);

    assertTrue(discordSink.notifyUser(event("evt-dm", 1, "acc-77", "sub-77"), "Crédit +100 MAD"));
    assertFalse(discordSink.notifyUser(event("evt-other", 1, "acc-88", "sub-other"), "Test"));
    verify(jda).retrieveUserById("discord-user-77");
  }

  private static TransactionCreatedEvent event(
      String eventId, int schemaVersion, String accountId) {
    return event(eventId, schemaVersion, accountId, "sub-actor");
  }

  private static TransactionCreatedEvent event(
      String eventId, int schemaVersion, String accountId, String actorId) {
    return new TransactionCreatedEvent(
        eventId,
        schemaVersion,
        10L,
        accountId,
        7L,
        "CREDIT",
        new BigDecimal("100.00"),
        "MAD",
        new BigDecimal("500.00"),
        actorId,
        Instant.parse("2026-12-10T12:00:00Z"));
  }
}
