package io.github.bahtoureoumartoure.ebank.apigatewayservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "CORS_ALLOWED_ORIGINS=https://app.ebank.example.com")
@ActiveProfiles("test")
@AutoConfigureWebTestClient
class GatewayCustomCorsOriginTest {
  @Autowired private WebTestClient webTestClient;

  @Test
  void allowsConfiguredExternalOriginAndRejectsLocalhost() {
    webTestClient
        .options()
        .uri("/api/accounts")
        .header("Origin", "https://app.ebank.example.com")
        .header("Access-Control-Request-Method", "GET")
        .exchange()
        .expectStatus()
        .isOk()
        .expectHeader()
        .valueEquals("Access-Control-Allow-Origin", "https://app.ebank.example.com");

    webTestClient
        .options()
        .uri("/api/accounts")
        .header("Origin", "http://localhost:4200")
        .header("Access-Control-Request-Method", "GET")
        .exchange()
        .expectStatus()
        .isForbidden()
        .expectHeader()
        .doesNotExist("Access-Control-Allow-Origin");
  }
}
