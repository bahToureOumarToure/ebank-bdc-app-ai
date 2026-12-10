package io.github.bahtoureoumartoure.ebank.apigatewayservice.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakReactiveJwtAuthenticationConverterTest {
  private final KeycloakReactiveJwtAuthenticationConverter converter =
      new KeycloakReactiveJwtAuthenticationConverter();

  @Test
  void mapsKeycloakRealmRolesAndPrincipalInReactiveFlow() {
    Jwt jwt =
        Jwt.withTokenValue("gateway-token")
            .header("alg", "RS256")
            .subject("sub-789")
            .claim("preferred_username", "omar.admin")
            .claim("realm_access", Map.of("roles", List.of("admin", "USER")))
            .build();

    var authentication = converter.convert(jwt).block();
    Set<String> authorities =
        authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toSet());

    assertEquals("omar.admin", authentication.getName());
    assertTrue(authorities.contains("ROLE_ADMIN"));
    assertTrue(authorities.contains("ROLE_USER"));
  }
}
