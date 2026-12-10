package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

// Gère la liaison sécurisée d'un compte Discord à un utilisateur Keycloak par code à usage unique.
@Service
public class DiscordIdentityLinkService {
  private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  private static final int CODE_LENGTH = 8;
  private static final Duration CODE_TTL = Duration.ofMinutes(10);
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  private final Clock clock;
  private final Map<String, PendingLink> pendingCodes = new ConcurrentHashMap<>();
  private final Map<String, String> discordToUserId = new ConcurrentHashMap<>();
  private final Map<String, String> userIdToDiscord = new ConcurrentHashMap<>();

  @Autowired
  public DiscordIdentityLinkService() {
    this(Clock.systemUTC());
  }

  public DiscordIdentityLinkService(Clock clock) {
    this.clock = clock;
  }

  public DiscordLinkCodeResponse generateOneTimeCode(String keycloakUserId) {
    if (keycloakUserId == null || keycloakUserId.isBlank()) {
      throw new IllegalArgumentException("Authenticated user identity is required");
    }
    Instant now = clock.instant();
    pendingCodes.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));

    String code = generateRandomCode();
    Instant expiresAt = now.plus(CODE_TTL);
    pendingCodes.put(code, new PendingLink(keycloakUserId, expiresAt));
    return new DiscordLinkCodeResponse(code, expiresAt);
  }

  public Optional<String> redeemCode(String discordUserId, String rawCode) {
    if (discordUserId == null || discordUserId.isBlank() || rawCode == null || rawCode.isBlank()) {
      return Optional.empty();
    }
    String normalizedCode = rawCode.trim().toUpperCase(Locale.ROOT);
    // Consomme le code atomiquement pour empêcher toute réutilisation.
    PendingLink pending = pendingCodes.remove(normalizedCode);
    if (pending == null || pending.expiresAt().isBefore(clock.instant())) {
      return Optional.empty();
    }
    String keycloakUserId = pending.keycloakUserId();
    // Maintient la cohérence 1-à-1 en cas de reliaison d'un compte.
    String previousDiscord = userIdToDiscord.put(keycloakUserId, discordUserId);
    if (previousDiscord != null && !previousDiscord.equals(discordUserId)) {
      discordToUserId.remove(previousDiscord, keycloakUserId);
    }
    String previousUser = discordToUserId.put(discordUserId, keycloakUserId);
    if (previousUser != null && !previousUser.equals(keycloakUserId)) {
      userIdToDiscord.remove(previousUser, discordUserId);
    }
    return Optional.of(keycloakUserId);
  }

  public Optional<String> findLinkedUserId(String discordUserId) {
    if (discordUserId == null || discordUserId.isBlank()) {
      return Optional.empty();
    }
    return Optional.ofNullable(discordToUserId.get(discordUserId));
  }

  public Optional<String> findLinkedDiscordUserId(String keycloakUserId) {
    if (keycloakUserId == null || keycloakUserId.isBlank()) {
      return Optional.empty();
    }
    return Optional.ofNullable(userIdToDiscord.get(keycloakUserId));
  }

  private static String generateRandomCode() {
    StringBuilder builder = new StringBuilder(CODE_LENGTH);
    for (int i = 0; i < CODE_LENGTH; i++) {
      builder.append(CODE_ALPHABET.charAt(SECURE_RANDOM.nextInt(CODE_ALPHABET.length())));
    }
    return builder.toString();
  }

  private record PendingLink(String keycloakUserId, Instant expiresAt) {}
}
