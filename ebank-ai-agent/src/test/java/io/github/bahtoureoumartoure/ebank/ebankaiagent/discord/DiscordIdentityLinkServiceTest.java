package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class DiscordIdentityLinkServiceTest {

  @Test
  void generatesOneTimeCodeAndRejectsReplayAndExpiration() {
    AtomicReference<Instant> currentTime =
        new AtomicReference<>(Instant.parse("2026-12-10T12:00:00Z"));
    Clock mutableClock =
        new Clock() {
          @Override
          public ZoneOffset getZone() {
            return ZoneOffset.UTC;
          }

          @Override
          public Clock withZone(java.time.ZoneId zone) {
            return this;
          }

          @Override
          public Instant instant() {
            return currentTime.get();
          }
        };

    DiscordIdentityLinkService service = new DiscordIdentityLinkService(mutableClock);

    assertThrows(IllegalArgumentException.class, () -> service.generateOneTimeCode(" "));
    assertTrue(service.findLinkedUserId("discord-42").isEmpty());

    DiscordLinkCodeResponse response = service.generateOneTimeCode("keycloak-sub-7");
    assertEquals(8, response.code().length());

    assertEquals("keycloak-sub-7", service.redeemCode("discord-42", response.code()).orElseThrow());
    assertEquals("keycloak-sub-7", service.findLinkedUserId("discord-42").orElseThrow());
    assertEquals("discord-42", service.findLinkedDiscordUserId("keycloak-sub-7").orElseThrow());
    // Un second usage du même code doit être refusé.
    assertTrue(service.redeemCode("discord-99", response.code()).isEmpty());

    DiscordLinkCodeResponse relink = service.generateOneTimeCode("keycloak-sub-7");
    assertEquals("keycloak-sub-7", service.redeemCode("discord-43", relink.code()).orElseThrow());
    assertEquals("discord-43", service.findLinkedDiscordUserId("keycloak-sub-7").orElseThrow());
    assertTrue(service.findLinkedUserId("discord-42").isEmpty());

    DiscordLinkCodeResponse expired = service.generateOneTimeCode("keycloak-sub-8");
    currentTime.set(Instant.parse("2026-12-10T12:11:00Z"));
    assertTrue(service.redeemCode("discord-88", expired.code()).isEmpty());
  }
}
