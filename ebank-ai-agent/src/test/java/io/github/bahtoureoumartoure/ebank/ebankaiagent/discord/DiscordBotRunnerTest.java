package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.function.Function;
import net.dv8tion.jda.api.JDA;
import org.junit.jupiter.api.Test;

class DiscordBotRunnerTest {

  @Test
  @SuppressWarnings("unchecked")
  void doesNotStartWhenTokenIsMissingOrBlank() {
    Function<String, JDA> factory = mock(Function.class);
    DiscordBotRunner nullTokenRunner =
        new DiscordBotRunner(new DiscordProperties(true, null), factory);
    DiscordBotRunner blankTokenRunner =
        new DiscordBotRunner(new DiscordProperties(true, "   "), factory);

    nullTokenRunner.start();
    blankTokenRunner.start();

    assertFalse(nullTokenRunner.isRunning());
    assertFalse(blankTokenRunner.isRunning());
    verify(factory, never()).apply(anyString());
  }

  @Test
  @SuppressWarnings("unchecked")
  void startsAndStopsJdaWhenTokenIsConfigured() {
    JDA jda = mock(JDA.class);
    Function<String, JDA> factory = mock(Function.class);
    when(factory.apply("test-discord-token")).thenReturn(jda);
    DiscordBotRunner runner =
        new DiscordBotRunner(new DiscordProperties(true, "test-discord-token"), factory);

    runner.start();

    assertTrue(runner.isRunning());
    assertTrue(runner.currentJda().isPresent());
    verify(factory).apply("test-discord-token");

    runner.stop();

    assertFalse(runner.isRunning());
    assertTrue(runner.currentJda().isEmpty());
    verify(jda).shutdown();
  }

  @Test
  @SuppressWarnings("unchecked")
  void doesNotStartWhenTokenUsesTemplatePlaceholder() {
    Function<String, JDA> factory = mock(Function.class);
    DiscordBotRunner runner =
        new DiscordBotRunner(new DiscordProperties(true, "change-me-discord-bot-token"), factory);

    runner.start();

    assertFalse(runner.isRunning());
    assertTrue(runner.currentJda().isEmpty());
    verify(factory, never()).apply(anyString());
  }

  @Test
  @SuppressWarnings("unchecked")
  void catchesJdaStartupFailureWithoutAbortingApplicationStart() {
    Function<String, JDA> factory = mock(Function.class);
    when(factory.apply("invalid-token"))
        .thenThrow(new IllegalStateException("The provided token is invalid!"));
    DiscordBotRunner runner =
        new DiscordBotRunner(new DiscordProperties(true, "invalid-token"), factory);

    runner.start();

    assertFalse(runner.isRunning());
    assertTrue(runner.currentJda().isEmpty());
    verify(factory).apply("invalid-token");
  }
}
