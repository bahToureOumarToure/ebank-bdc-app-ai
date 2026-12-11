package io.github.bahtoureoumartoure.ebank.ebankaiagent.security;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import java.util.Map;
import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// Relaye le jeton Bearer JWT de l'utilisateur authentifié vers les serveurs MCP account et
// customer, y compris à travers les threads asynchrones du transport Streamable HTTP.
@Configuration
public class McpJwtRelayConfiguration {
  static final String AUTHORIZATION_CONTEXT_KEY = "ebank.authorization";

  @Bean
  McpClientCustomizer<McpClient.SyncSpec> mcpJwtTransportContextCustomizer() {
    return (clientName, spec) ->
        // Capture le JWT sur le thread HTTP appelant pour le propager via le Context Reactor
        // lors des échanges MCP asynchrones (initialize, notifications/initialized, listTools,
        // callTool).
        spec.transportContextProvider(McpJwtRelayConfiguration::currentTransportContext);
  }

  @Bean
  McpSyncHttpClientRequestCustomizer mcpJwtRelayCustomizer() {
    return (requestBuilder, method, endpoint, body, context) -> {
      String authorization = resolveAuthorizationHeader(context);
      if (authorization != null && !authorization.isBlank()) {
        // Positionne l'en-tête Authorization sur les requêtes HTTP MCP sans jamais journaliser le
        // jeton.
        requestBuilder.setHeader(HttpHeaders.AUTHORIZATION, authorization);
      }
    };
  }

  static McpTransportContext currentTransportContext() {
    String authorization = extractBearerFromSecurityContext();
    if (authorization == null) {
      return McpTransportContext.EMPTY;
    }
    return McpTransportContext.create(Map.of(AUTHORIZATION_CONTEXT_KEY, authorization));
  }

  private static String resolveAuthorizationHeader(McpTransportContext context) {
    if (context != null) {
      Object propagated = context.get(AUTHORIZATION_CONTEXT_KEY);
      if (propagated instanceof String header && !header.isBlank()) {
        return header;
      }
    }
    return extractBearerFromSecurityContext();
  }

  private static String extractBearerFromSecurityContext() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
      String tokenValue = jwtAuthentication.getToken().getTokenValue();
      if (tokenValue != null && !tokenValue.isBlank()) {
        return "Bearer " + tokenValue;
      }
    }
    return null;
  }
}
