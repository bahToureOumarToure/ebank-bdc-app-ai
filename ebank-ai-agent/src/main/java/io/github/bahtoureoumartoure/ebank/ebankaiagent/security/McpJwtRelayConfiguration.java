package io.github.bahtoureoumartoure.ebank.ebankaiagent.security;

import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Relaye le jeton Bearer JWT de l'utilisateur authentifié vers les serveurs MCP account et
// customer.
@Configuration
public class McpJwtRelayConfiguration {

  @Bean
  McpSyncHttpClientRequestCustomizer mcpJwtRelayCustomizer() {
    return (requestBuilder, method, endpoint, body, context) -> {
      Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
      if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
        // Ajoute l'en-tête Authorization sur les requêtes HTTP MCP sans jamais journaliser le
        // jeton.
        requestBuilder.header(
            HttpHeaders.AUTHORIZATION, "Bearer " + jwtAuthentication.getToken().getTokenValue());
      }
    };
  }
}
