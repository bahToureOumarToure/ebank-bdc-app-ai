package io.github.bahtoureoumartoure.ebank;

import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import java.math.BigDecimal;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@EnableFeignClients
public class AcountClientApplication {

  public static void main(String[] args) {

    SpringApplication.run(AcountClientApplication.class, args);
  }

  @Bean
  // Permet de couper le jeu de données d'amorçage dans les tests d'intégration Kafka isolés.
  @ConditionalOnProperty(name = "ebank.seed.enabled", havingValue = "true", matchIfMissing = true)
  CommandLineRunner commandLineRunner(EBankService ebankService) {
    return args -> {
      ebankService.saveNewAccount(
          new BigDecimal("65000"), AccountType.CURRENT_ACCOUNT, "MAD", Long.valueOf(1));
      ebankService.saveNewAccount(
          new BigDecimal("55000"), AccountType.CURRENT_ACCOUNT, "MAD", Long.valueOf(1));
      ebankService.saveNewAccount(
          new BigDecimal("10000"), AccountType.CURRENT_ACCOUNT, "MAD", Long.valueOf(2));
      ebankService
          .getAllAccounts()
          .forEach(account -> {
            for (int i = 0; i < 5; i++) {
              ebankService.credit(
                  account.getId(),
                  BigDecimal.valueOf(Math.round((230000 + Math.random() * 1000) * 100), 2));
              ebankService.debit(
                  account.getId(),
                  BigDecimal.valueOf(Math.round((200 + Math.random() * 23000) * 100), 2));
            }
          });
    };
  }
}
