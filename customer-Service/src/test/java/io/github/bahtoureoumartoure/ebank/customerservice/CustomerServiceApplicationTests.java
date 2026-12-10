package io.github.bahtoureoumartoure.ebank.customerservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
// Isole le test de contexte de la découverte Eureka et de Config Server.
@ActiveProfiles("test")
class CustomerServiceApplicationTests {

  @Test
  void contextLoads() {}
}
