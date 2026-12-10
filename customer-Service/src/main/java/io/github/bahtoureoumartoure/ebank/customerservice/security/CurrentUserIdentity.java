package io.github.bahtoureoumartoure.ebank.customerservice.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Extrait l'identifiant Keycloak (sub) et le rôle ADMIN depuis le contexte de sécurité courant.
public final class CurrentUserIdentity {
  private CurrentUserIdentity() {}

  public static String currentUserId(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new AccessDeniedException("Authenticated user identity is missing");
    }
    String userId;
    if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
      userId = jwtAuthentication.getToken().getSubject();
    } else {
      userId = authentication.getName();
    }
    if (userId == null || userId.isBlank()) {
      throw new AccessDeniedException("Authenticated user identity is missing");
    }
    return userId;
  }

  public static boolean isAdmin(Authentication authentication) {
    return authentication != null
        && authentication.getAuthorities().stream()
            .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
  }
}
