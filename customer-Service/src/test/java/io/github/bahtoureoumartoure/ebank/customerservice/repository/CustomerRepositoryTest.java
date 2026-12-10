package io.github.bahtoureoumartoure.ebank.customerservice.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class CustomerRepositoryTest {
  @Autowired private CustomerRepository customerRepository;

  @Test
  void findsByUserIdAndDiscordUserIdAndEnforcesUniqueUserId() {
    customerRepository.saveAndFlush(
        Customer.builder()
            .userId("keycloak-sub-1")
            .name("Amina")
            .email("amina@example.com")
            .phone("+212600000001")
            .discordUserId("discord-1")
            .build());

    assertEquals(
        "Amina", customerRepository.findByUserId("keycloak-sub-1").orElseThrow().getName());
    assertTrue(customerRepository.findByDiscordUserId("discord-1").isPresent());

    Customer duplicate =
        Customer.builder()
            .userId("keycloak-sub-1")
            .name("Autre")
            .email("autre@example.com")
            .build();
    assertThrows(
        DataIntegrityViolationException.class, () -> customerRepository.saveAndFlush(duplicate));
  }
}
