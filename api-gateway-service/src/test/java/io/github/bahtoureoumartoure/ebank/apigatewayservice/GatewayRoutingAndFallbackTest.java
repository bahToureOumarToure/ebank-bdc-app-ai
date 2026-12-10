package io.github.bahtoureoumartoure.ebank.apigatewayservice;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureWebTestClient
class GatewayRoutingAndFallbackTest {
  @Autowired private RouteLocator routeLocator;
  @Autowired private WebTestClient webTestClient;

  @Test
  void registersNamedRoutesForAccountCustomerAndAgent() {
    Map<String, String> routesById =
        routeLocator
            .getRoutes()
            .collect(Collectors.toMap(Route::getId, route -> route.getUri().toString()))
            .block();

    assertEquals("lb://ACCOUNT-SERVICE", routesById.get("account-service"));
    assertEquals("lb://CUSTOMER-SERVICE", routesById.get("customer-service"));
    assertEquals("lb://EBANK-AI-AGENT", routesById.get("ebank-ai-agent"));
  }

  @Test
  void returnsProblemDetail503ForKnownAndUnknownFallbackServices() {
    webTestClient
        .get()
        .uri("/fallback/account-service")
        .exchange()
        .expectStatus()
        .isEqualTo(503)
        .expectBody()
        .jsonPath("$.title")
        .isEqualTo("Service unavailable")
        .jsonPath("$.status")
        .isEqualTo(503)
        .jsonPath("$.detail")
        .value(detail ->
            assertEquals("Le service account-service est temporairement indisponible.", detail));

    webTestClient
        .post()
        .uri("/fallback/ebank-ai-agent")
        .exchange()
        .expectStatus()
        .isEqualTo(503)
        .expectBody()
        .jsonPath("$.title")
        .isEqualTo("Service unavailable");

    webTestClient
        .get()
        .uri("/fallback/unexpected-input")
        .exchange()
        .expectStatus()
        .isEqualTo(503)
        .expectBody()
        .jsonPath("$.detail")
        .value(
            detail -> assertEquals("Le service distant est temporairement indisponible.", detail));
  }

  @Test
  void allowsAngularOriginInCorsPreflight() {
    // Le preflight CORS cible une route Gateway gérée par RoutePredicateHandlerMapping
    // (globalcors).
    webTestClient
        .options()
        .uri("/api/accounts")
        .header("Origin", "http://localhost:4200")
        .header("Access-Control-Request-Method", "GET")
        .exchange()
        .expectStatus()
        .isOk()
        .expectHeader()
        .valueEquals("Access-Control-Allow-Origin", "http://localhost:4200");
  }

  @Test
  void exposesActuatorHealthEndpoint() {
    webTestClient
        .get()
        .uri("/actuator/health")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.status")
        .isEqualTo("UP");
  }

  @Test
  void rejectsUnauthenticatedApiAndChatRequestsWith401() {
    webTestClient.get().uri("/api/accounts").exchange().expectStatus().isUnauthorized();
    webTestClient
        .get()
        .uri("/chat?query=bonjour&conversationId=c1")
        .exchange()
        .expectStatus()
        .isUnauthorized();
  }

  @Test
  void rejectsNonBearerStateChangingRequestWithoutCsrfToken() {
    webTestClient.post().uri("/api/accounts").exchange().expectStatus().isForbidden();
  }
}
