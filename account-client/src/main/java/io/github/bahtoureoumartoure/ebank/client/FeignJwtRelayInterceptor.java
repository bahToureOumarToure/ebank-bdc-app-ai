package io.github.bahtoureoumartoure.ebank.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

// Propage le jeton Bearer JWT de l'appelant vers customer-service sur chaque requête OpenFeign.
@Component
public class FeignJwtRelayInterceptor implements RequestInterceptor {

  @Override
  public void apply(RequestTemplate template) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
      // Relaye uniquement le jeton du contexte courant sans jamais l'enregistrer dans les logs.
      template.header(
          HttpHeaders.AUTHORIZATION, "Bearer " + jwtAuthentication.getToken().getTokenValue());
    }
  }
}
