package io.github.bahtoureoumartoure.ebank.ebankaiagent.event;

import io.github.bahtoureoumartoure.ebank.ebankaiagent.discord.DiscordBotRunner;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.discord.DiscordIdentityLinkService;
import java.util.Optional;
import net.dv8tion.jda.api.JDA;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

// Notifie facultativement l'utilisateur en message privé Discord s'il a lié son compte via !link.
@Component
public class DiscordTransactionNotificationSink implements TransactionNotificationSink {
  private static final Logger LOGGER =
      LoggerFactory.getLogger(DiscordTransactionNotificationSink.class);

  private final DiscordIdentityLinkService identityLinkService;
  private final ObjectProvider<DiscordBotRunner> botRunnerProvider;

  public DiscordTransactionNotificationSink(
      DiscordIdentityLinkService identityLinkService,
      ObjectProvider<DiscordBotRunner> botRunnerProvider) {
    this.identityLinkService = identityLinkService;
    this.botRunnerProvider = botRunnerProvider;
  }

  @Override
  public boolean notifyUser(TransactionCreatedEvent event, String formattedMessage) {
    if (event == null || event.actorId() == null || event.actorId().isBlank()) {
      return false;
    }
    Optional<String> discordUserId = identityLinkService.findLinkedDiscordUserId(event.actorId());
    if (discordUserId.isEmpty()) {
      return false;
    }
    DiscordBotRunner runner = botRunnerProvider.getIfAvailable();
    Optional<JDA> jda = runner != null ? runner.currentJda() : Optional.empty();
    if (jda.isEmpty()) {
      return false;
    }

    String targetDiscordId = discordUserId.get();
    try {
      jda.get()
          .retrieveUserById(targetDiscordId)
          .queue(
              user ->
                  user.openPrivateChannel()
                      .queue(
                          channel ->
                              channel
                                  .sendMessage(formattedMessage)
                                  .queue(
                                      ignored -> {},
                                      error ->
                                          LOGGER.warn(
                                              "Discord DM failed for eventId={} reason={}",
                                              sanitizeForLog(event.eventId()),
                                              sanitizeForLog(error.getMessage()))),
                          error ->
                              LOGGER.warn(
                                  "Could not open Discord DM for eventId={} reason={}",
                                  sanitizeForLog(event.eventId()),
                                  sanitizeForLog(error.getMessage()))),
              error ->
                  LOGGER.warn(
                      "Could not resolve Discord user for eventId={} reason={}",
                      sanitizeForLog(event.eventId()),
                      sanitizeForLog(error.getMessage())));
      return true;
    } catch (RuntimeException ex) {
      LOGGER.warn(
          "Discord notification error for eventId={} reason={}",
          sanitizeForLog(event.eventId()),
          sanitizeForLog(ex.getMessage()));
      return false;
    }
  }

  private static String sanitizeForLog(String value) {
    return value == null ? "unknown" : value.replaceAll("[\\r\\n\\t]", "_");
  }
}
