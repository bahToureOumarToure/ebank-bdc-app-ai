package io.github.bahtoureoumartoure.ebank.customerservice.repository;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

}
