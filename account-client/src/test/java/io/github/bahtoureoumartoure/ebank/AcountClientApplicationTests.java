package io.github.bahtoureoumartoure.ebank;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
// Isole le chargement du contexte des services externes et du port gRPC fixe.
@ActiveProfiles("test")
class AcountClientApplicationTests {

  @Test
  void contextLoads() {}
}
