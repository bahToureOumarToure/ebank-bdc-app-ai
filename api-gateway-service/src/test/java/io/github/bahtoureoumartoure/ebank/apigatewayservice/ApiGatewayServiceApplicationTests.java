package io.github.bahtoureoumartoure.ebank.apigatewayservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
// Coupe la découverte Eureka pour un test de contexte déterministe.
@ActiveProfiles("test")
class ApiGatewayServiceApplicationTests {

  @Test
  void contextLoads() {}
}
