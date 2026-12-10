package io.github.bahtoureoumartoure.ebank.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import feign.FeignException;
import feign.Request;
import io.github.bahtoureoumartoure.ebank.client.CustomerClient;
import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.InvalidCustomerIdException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
// Isole les tests Feign de la découverte Eureka et du port gRPC fixe.
@ActiveProfiles("test")
class CustomerLookupServiceTest {
  @Autowired private CustomerLookupService customerLookupService;
  @MockitoBean private CustomerClient customerClient;

  @Test
  void returnsUnknownCustomerWhenReadLookupFails() {
    when(customerClient.getCustomerById(42L)).thenThrow(new IllegalStateException("unavailable"));

    AccountCustomerResponse result = customerLookupService.findCustomerForRead(42L);

    assertEquals(42L, result.id());
    assertEquals("Unknown customer", result.name());
  }

  @Test
  void requiresExistingCustomerBeforeAccountCreation() {
    AccountCustomerResponse customer =
        new AccountCustomerResponse(42L, "Amina", "amina@example.com");
    when(customerClient.getCustomerById(42L)).thenReturn(customer);

    assertEquals(customer, customerLookupService.requireCustomer(42L));
  }

  @Test
  void mapsRemoteNotFoundAndRejectsInvalidIds() {
    Request request =
        Request.create(
            Request.HttpMethod.GET,
            "http://localhost/api/customers/404",
            Map.of(),
            null,
            StandardCharsets.UTF_8);
    when(customerClient.getCustomerById(404L))
        .thenThrow(new FeignException.NotFound("not found", request, null, Map.of()));

    assertThrows(
        CustomerNotFoundException.class, () -> customerLookupService.requireCustomer(404L));
    assertThrows(InvalidCustomerIdException.class, () -> customerLookupService.requireCustomer(0L));
  }

  @Test
  void resolvesCurrentCustomerFromMeEndpointAndMapsNotFound() {
    AccountCustomerResponse customer =
        new AccountCustomerResponse(42L, "Amina", "amina@example.com");
    when(customerClient.getMyCustomer()).thenReturn(customer);
    assertEquals(customer, customerLookupService.requireCurrentCustomer());

    Request request =
        Request.create(
            Request.HttpMethod.GET,
            "http://localhost/api/customers/me",
            Map.of(),
            null,
            StandardCharsets.UTF_8);
    when(customerClient.getMyCustomer())
        .thenThrow(new FeignException.NotFound("not found", request, null, Map.of()));
    assertThrows(
        CustomerNotFoundException.class, () -> customerLookupService.requireCurrentCustomer());
  }
}
