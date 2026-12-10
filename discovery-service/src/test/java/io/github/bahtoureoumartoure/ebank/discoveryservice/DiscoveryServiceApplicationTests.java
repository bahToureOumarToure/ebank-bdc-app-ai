package io.github.bahtoureoumartoure.ebank.discoveryservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
// Garde le registre Eureka isolé pendant le test de contexte.
@ActiveProfiles("test")
class DiscoveryServiceApplicationTests {

  @Test
  void contextLoads() {}
}
