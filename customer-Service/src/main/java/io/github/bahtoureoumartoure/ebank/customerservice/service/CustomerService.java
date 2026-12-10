package io.github.bahtoureoumartoure.ebank.customerservice.service;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.OnboardCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
public class CustomerService {
  private final CustomerRepository customerRepository;

  public CustomerService(CustomerRepository customerRepository) {
    this.customerRepository = customerRepository;
  }

  @Transactional(readOnly = true)
  public List<Customer> getAllCustomers() {
    return customerRepository.findAll();
  }

  @Transactional(readOnly = true)
  public Customer getCustomerById(Long id) {
    return customerRepository.findById(id).orElseThrow(CustomerNotFoundException::new);
  }

  @Transactional(readOnly = true)
  public Customer getCustomerByUserId(String userId) {
    if (userId == null || userId.isBlank()) {
      throw new AccessDeniedException("Authenticated user identity is missing");
    }
    return customerRepository.findByUserId(userId).orElseThrow(CustomerNotFoundException::new);
  }

  @Transactional(readOnly = true)
  public Customer getCustomerForActor(Long id, String actorUserId, boolean isAdmin) {
    Customer customer = getCustomerById(id);
    // Vérifie la propriété côté service : un USER ne peut consulter que son propre profil client.
    if (!isAdmin && !Objects.equals(customer.getUserId(), actorUserId)) {
      throw new AccessDeniedException("You do not have access to this customer");
    }
    return customer;
  }

  @Transactional
  public OnboardingResult onboardCustomer(String userId, @Valid OnboardCustomerRequest request) {
    if (userId == null || userId.isBlank()) {
      throw new AccessDeniedException("Authenticated user identity is missing");
    }
    var existing = customerRepository.findByUserId(userId);
    if (existing.isPresent()) {
      // Garantit l'idempotence en cas d'appels répétés au premier login Angular.
      return new OnboardingResult(existing.get(), false);
    }

    String normalizedPhone =
        request.phone() == null || request.phone().isBlank() ? null : request.phone().trim();
    Customer customer =
        Customer.builder()
            .userId(userId)
            .name(request.name().trim())
            .email(request.email().trim())
            .phone(normalizedPhone)
            .build();
    try {
      return new OnboardingResult(customerRepository.save(customer), true);
    } catch (DataIntegrityViolationException exception) {
      return customerRepository
          .findByUserId(userId)
          .map(concurrent -> new OnboardingResult(concurrent, false))
          .orElseThrow(() -> exception);
    }
  }

  @Transactional
  public Customer createCustomer(@Valid CreateCustomerRequest request) {
    Customer customer = Customer.builder().name(request.name()).email(request.email()).build();
    return customerRepository.save(customer);
  }
}
