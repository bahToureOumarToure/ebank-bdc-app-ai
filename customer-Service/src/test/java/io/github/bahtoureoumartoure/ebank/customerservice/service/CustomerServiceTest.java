package io.github.bahtoureoumartoure.ebank.customerservice.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {
  @Mock private CustomerRepository customerRepository;
  @InjectMocks private CustomerService customerService;

  @Test
  void returnsAllCustomers() {
    List<Customer> customers =
        List.of(Customer.builder().id(1L).name("Amina").email("amina@example.com").build());
    when(customerRepository.findAll()).thenReturn(customers);

    assertSame(customers, customerService.getAllCustomers());
  }

  @Test
  void returnsCustomerById() {
    Customer customer = Customer.builder().id(1L).name("Amina").email("amina@example.com").build();
    when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));

    assertSame(customer, customerService.getCustomerById(1L));
  }

  @Test
  void throwsWhenCustomerDoesNotExist() {
    when(customerRepository.findById(7L)).thenReturn(Optional.empty());

    assertThrows(CustomerNotFoundException.class, () -> customerService.getCustomerById(7L));
  }

  @Test
  void createsCustomerFromValidatedRequest() {
    when(customerRepository.save(any(Customer.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    CreateCustomerRequest request = new CreateCustomerRequest("Amina", "amina@example.com");

    Customer result = customerService.createCustomer(request);

    assertEquals("Amina", result.getName());
    assertEquals("amina@example.com", result.getEmail());
    verify(customerRepository).save(any(Customer.class));
  }
}
