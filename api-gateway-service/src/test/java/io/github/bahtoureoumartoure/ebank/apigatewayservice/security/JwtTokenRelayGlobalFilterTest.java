package io.github.bahtoureoumartoure.ebank.apigatewayservice.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class JwtTokenRelayGlobalFilterTest {
  private final JwtTokenRelayGlobalFilter filter = new JwtTokenRelayGlobalFilter();

  @Test
  void relaysBearerJwtFromReactiveSecurityContext() {
    Jwt jwt =
        Jwt.withTokenValue("gateway-jwt-value").header("alg", "RS256").subject("sub-1").build();
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/api/accounts").build());
    AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
    GatewayFilterChain chain =
        ex -> {
          forwardedExchange.set(ex);
          return Mono.empty();
        };

    filter
        .filter(exchange, chain)
        .contextWrite(
            ReactiveSecurityContextHolder.withAuthentication(
                new JwtAuthenticationToken(jwt, List.of())))
        .block();

    assertEquals(
        "Bearer gateway-jwt-value",
        forwardedExchange.get().getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
  }

  @Test
  void leavesUnauthenticatedExchangeUntouched() {
    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/actuator/health").build());
    AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
    GatewayFilterChain chain =
        ex -> {
          forwardedExchange.set(ex);
          return Mono.empty();
        };

    filter.filter(exchange, chain).block();

    assertNull(
        forwardedExchange.get().getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
  }
}
