package io.github.bahtoureoumartoure.ebank.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import feign.RequestTemplate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class FeignJwtRelayInterceptorTest {
  private final FeignJwtRelayInterceptor interceptor = new FeignJwtRelayInterceptor();

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void relaysBearerTokenWhenJwtAuthenticationIsPresent() {
    Jwt jwt = Jwt.withTokenValue("jwt-token-value").header("alg", "RS256").subject("sub-1").build();
    SecurityContextHolder.getContext()
        .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    RequestTemplate template = new RequestTemplate();

    interceptor.apply(template);

    assertEquals(
        List.of("Bearer jwt-token-value"),
        List.copyOf(template.headers().get(HttpHeaders.AUTHORIZATION)));
  }

  @Test
  void omitsAuthorizationHeaderWhenUnauthenticated() {
    SecurityContextHolder.clearContext();
    RequestTemplate template = new RequestTemplate();

    interceptor.apply(template);

    assertFalse(template.headers().containsKey(HttpHeaders.AUTHORIZATION));
  }
}
