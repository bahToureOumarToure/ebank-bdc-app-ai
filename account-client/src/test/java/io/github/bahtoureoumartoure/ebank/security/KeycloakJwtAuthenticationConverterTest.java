package io.github.bahtoureoumartoure.ebank.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakJwtAuthenticationConverterTest {
  private final KeycloakJwtAuthenticationConverter converter =
      new KeycloakJwtAuthenticationConverter();

  @Test
  void mapsKeycloakRealmRolesAndPreferredUsername() {
    Jwt jwt =
        Jwt.withTokenValue("token-value")
            .header("alg", "RS256")
            .subject("sub-123")
            .claim("preferred_username", "amina.client")
            .claim("realm_access", Map.of("roles", List.of("user", "ROLE_ADMIN")))
            .build();

    var authentication = converter.convert(jwt);
    Set<String> authorities =
        authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toSet());

    assertEquals("amina.client", authentication.getName());
    assertTrue(authorities.contains("ROLE_USER"));
    assertTrue(authorities.contains("ROLE_ADMIN"));
  }

  @Test
  void fallsBackToSubjectWhenPreferredUsernameAndRealmAccessAreAbsent() {
    Jwt jwt = Jwt.withTokenValue("token-value").header("alg", "RS256").subject("sub-456").build();

    var authentication = converter.convert(jwt);

    assertEquals("sub-456", authentication.getName());
    assertTrue(authentication.getAuthorities().isEmpty());
  }
}
