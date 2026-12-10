package io.github.bahtoureoumartoure.ebank.customerservice.repository;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
  Optional<Customer> findByUserId(String userId);

  Optional<Customer> findByDiscordUserId(String discordUserId);
}
