package io.github.bahtoureoumartoure.ebank.customerservice.service;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import jakarta.validation.Valid;
import java.util.List;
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

  @Transactional
  public Customer createCustomer(@Valid CreateCustomerRequest request) {
    Customer customer = Customer.builder().name(request.name()).email(request.email()).build();
    return customerRepository.save(customer);
  }
}
