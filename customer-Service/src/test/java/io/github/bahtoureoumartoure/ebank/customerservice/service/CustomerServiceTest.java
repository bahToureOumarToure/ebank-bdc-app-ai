package io.github.bahtoureoumartoure.ebank.customerservice.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.OnboardCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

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
  void returnsCustomerByUserIdAndRejectsBlankUserId() {
    Customer customer =
        Customer.builder().id(1L).userId("sub-1").name("Amina").email("amina@example.com").build();
    when(customerRepository.findByUserId("sub-1")).thenReturn(Optional.of(customer));
    when(customerRepository.findByUserId("missing")).thenReturn(Optional.empty());

    assertSame(customer, customerService.getCustomerByUserId("sub-1"));
    assertThrows(
        CustomerNotFoundException.class, () -> customerService.getCustomerByUserId("missing"));
    assertThrows(AccessDeniedException.class, () -> customerService.getCustomerByUserId(" "));
  }

  @Test
  void enforcesCustomerOwnershipForNonAdminActors() {
    Customer customer =
        Customer.builder().id(1L).userId("sub-1").name("Amina").email("amina@example.com").build();
    when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));

    assertSame(customer, customerService.getCustomerForActor(1L, "sub-1", false));
    assertSame(customer, customerService.getCustomerForActor(1L, "admin-sub", true));
    assertThrows(
        AccessDeniedException.class, () -> customerService.getCustomerForActor(1L, "sub-2", false));
  }

  @Test
  void onboardsCustomerIdempotentlyFromUserSub() {
    when(customerRepository.findByUserId("sub-1")).thenReturn(Optional.empty());
    when(customerRepository.save(any(Customer.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    OnboardCustomerRequest request =
        new OnboardCustomerRequest(" Amina ", "amina@example.com", " +212600000001 ");

    OnboardingResult created = customerService.onboardCustomer("sub-1", request);
    assertTrue(created.created());
    assertEquals("sub-1", created.customer().getUserId());
    assertEquals("Amina", created.customer().getName());
    assertEquals("+212600000001", created.customer().getPhone());

    when(customerRepository.findByUserId("sub-1")).thenReturn(Optional.of(created.customer()));
    OnboardingResult replayed = customerService.onboardCustomer("sub-1", request);
    assertFalse(replayed.created());
    assertSame(created.customer(), replayed.customer());
    verify(customerRepository, times(1)).save(any(Customer.class));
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
