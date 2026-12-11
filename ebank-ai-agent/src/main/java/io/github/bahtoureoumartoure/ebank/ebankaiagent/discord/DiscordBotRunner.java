package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import net.dv8tion.jda.api.JDA;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

// Gère le cycle de vie du client JDA au démarrage et à l'arrêt de Spring sans bloquer /chat.
public class DiscordBotRunner implements SmartLifecycle {
  private static final Logger LOGGER = LoggerFactory.getLogger(DiscordBotRunner.class);
  private static final String PLACEHOLDER_PREFIX = "change-me";

  private final DiscordProperties properties;
  private final Function<String, JDA> jdaFactory;
  private final AtomicReference<JDA> jdaRef = new AtomicReference<>();

  public DiscordBotRunner(DiscordProperties properties, Function<String, JDA> jdaFactory) {
    this.properties = properties;
    this.jdaFactory = jdaFactory;
  }

  @Override
  public void start() {
    String token = properties.token();
    if (isUnconfiguredToken(token)) {
      // Permet à l'agent REST /chat de démarrer si DISCORD_TOKEN est vide ou encore factice.
      LOGGER.info("Discord bot disabled: DISCORD_TOKEN is not configured.");
      return;
    }
    if (jdaRef.get() == null) {
      try {
        JDA jda = jdaFactory.apply(token.trim());
        if (!jdaRef.compareAndSet(null, jda)) {
          jda.shutdown();
        }
      } catch (RuntimeException exception) {
        // Un jeton invalide ou une panne Discord ne doit jamais empêcher /chat et Kafka de
        // démarrer.
        LOGGER.warn(
            "Discord bot failed to start ({}); REST /chat and Kafka consumer remain available.",
            exception.getClass().getSimpleName());
      }
    }
  }

  private static boolean isUnconfiguredToken(String token) {
    if (token == null || token.isBlank()) {
      return true;
    }
    return token.trim().toLowerCase(Locale.ROOT).startsWith(PLACEHOLDER_PREFIX);
  }

  @Override
  public void stop() {
    JDA jda = jdaRef.getAndSet(null);
    if (jda != null) {
      // Ferme proprement la connexion WebSocket Discord lors de l'arrêt de Spring.
      jda.shutdown();
    }
  }

  @Override
  public boolean isRunning() {
    return jdaRef.get() != null;
  }

  public Optional<JDA> currentJda() {
    return Optional.ofNullable(jdaRef.get());
  }
}
