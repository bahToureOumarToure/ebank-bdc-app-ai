package io.github.bahtoureoumartoure.ebank.customerservice.security;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

// Convertit les rôles Keycloak (realm_access.roles) en GrantedAuthority ROLE_* pour
// customer-service.
public class KeycloakJwtAuthenticationConverter
    implements Converter<Jwt, AbstractAuthenticationToken> {
  private final JwtGrantedAuthoritiesConverter defaultAuthoritiesConverter =
      new JwtGrantedAuthoritiesConverter();

  @Override
  public AbstractAuthenticationToken convert(Jwt jwt) {
    Set<GrantedAuthority> authorities = new LinkedHashSet<>();
    Collection<GrantedAuthority> scopeAuthorities = defaultAuthoritiesConverter.convert(jwt);
    if (scopeAuthorities != null) {
      authorities.addAll(scopeAuthorities);
    }

    Object realmAccessClaim = jwt.getClaim("realm_access");
    if (realmAccessClaim instanceof Map<?, ?> realmAccess) {
      Object rolesClaim = realmAccess.get("roles");
      if (rolesClaim instanceof Collection<?> roles) {
        for (Object role : roles) {
          if (role != null) {
            String normalized = role.toString().trim().toUpperCase(Locale.ROOT);
            if (!normalized.isEmpty()) {
              // Évite de dupliquer le préfixe si Keycloak porte déjà un rôle ROLE_*.
              String authority = normalized.startsWith("ROLE_") ? normalized : "ROLE_" + normalized;
              authorities.add(new SimpleGrantedAuthority(authority));
            }
          }
        }
      }
    }

    String preferredUsername = jwt.getClaimAsString("preferred_username");
    String principalName =
        (preferredUsername != null && !preferredUsername.isBlank())
            ? preferredUsername
            : jwt.getSubject();
    return new JwtAuthenticationToken(jwt, authorities, principalName);
  }
}
