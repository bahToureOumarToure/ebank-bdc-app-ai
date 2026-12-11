package io.github.bahtoureoumartoure.ebank.ebankaiagent.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import io.modelcontextprotocol.common.McpTransportContext;
import java.net.URI;
import java.net.http.HttpRequest;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class McpJwtRelayConfigurationTest {
  private final McpSyncHttpClientRequestCustomizer customizer =
      new McpJwtRelayConfiguration().mcpJwtRelayCustomizer();

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void addsAuthorizationHeaderWhenJwtIsInSecurityContext() {
    Jwt jwt = Jwt.withTokenValue("mcp-jwt-token").header("alg", "RS256").subject("sub-1").build();
    SecurityContextHolder.getContext()
        .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:8081/mcp"));

    customizer.customize(builder, "POST", URI.create("http://localhost:8081/mcp"), "{}", null);
    HttpRequest request = builder.POST(HttpRequest.BodyPublishers.noBody()).build();

    assertEquals(
        List.of("Bearer mcp-jwt-token"), request.headers().allValues(HttpHeaders.AUTHORIZATION));
  }

  @Test
  void propagatesJwtViaMcpTransportContextAcrossAsyncThreads() {
    Jwt jwt =
        Jwt.withTokenValue("async-mcp-jwt-token").header("alg", "RS256").subject("sub-2").build();
    SecurityContextHolder.getContext()
        .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

    // Capture le contexte sur le thread HTTP appelant, puis simule un thread asynchrone Reactor.
    McpTransportContext transportContext = McpJwtRelayConfiguration.currentTransportContext();
    SecurityContextHolder.clearContext();

    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:8081/mcp"));
    customizer.customize(
        builder, "POST", URI.create("http://localhost:8081/mcp"), "{}", transportContext);
    HttpRequest request = builder.POST(HttpRequest.BodyPublishers.noBody()).build();

    assertEquals(
        List.of("Bearer async-mcp-jwt-token"),
        request.headers().allValues(HttpHeaders.AUTHORIZATION));
  }

  @Test
  void returnsEmptyTransportContextWhenUnauthenticated() {
    SecurityContextHolder.clearContext();
    assertSame(McpTransportContext.EMPTY, McpJwtRelayConfiguration.currentTransportContext());
  }

  @Test
  void leavesHeadersUntouchedWhenUnauthenticated() {
    SecurityContextHolder.clearContext();
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:8081/mcp"));

    customizer.customize(
        builder, "POST", URI.create("http://localhost:8081/mcp"), "{}", McpTransportContext.EMPTY);
    HttpRequest request = builder.POST(HttpRequest.BodyPublishers.noBody()).build();

    assertTrue(request.headers().allValues(HttpHeaders.AUTHORIZATION).isEmpty());
  }
}
