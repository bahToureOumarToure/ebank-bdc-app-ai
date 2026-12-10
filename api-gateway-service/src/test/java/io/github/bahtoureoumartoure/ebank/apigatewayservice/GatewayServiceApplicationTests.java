// Ce test reste dans le package de l'application pour que Spring trouve sa configuration.
package io.github.bahtoureoumartoure.ebank.apigatewayservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
// Coupe Config Server et Eureka pour des tests de contexte déterministes.
@ActiveProfiles("test")
class GatewayServiceApplicationTests {

  @Test
  void contextLoads() {}
}
