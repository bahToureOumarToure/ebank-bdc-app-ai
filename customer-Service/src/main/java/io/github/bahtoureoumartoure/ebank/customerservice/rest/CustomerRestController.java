package io.github.bahtoureoumartoure.ebank.customerservice.rest;

import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerDtoMapper;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerResponse;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
public class CustomerRestController {
  private final CustomerService customerService;

  public CustomerRestController(CustomerService customerService) {
    this.customerService = customerService;
  }

  @GetMapping
  // Autorise la consultation des clients aux rôles USER et ADMIN.
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  @Operation(summary = "List customers")
  public List<CustomerResponse> getAllCustomers() {
    return customerService.getAllCustomers().stream().map(CustomerDtoMapper::toResponse).toList();
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  @Operation(summary = "Get a customer by id")
  public CustomerResponse getCustomerById(@PathVariable Long id) {
    return CustomerDtoMapper.toResponse(customerService.getCustomerById(id));
  }

  @PostMapping
  // Réserve la création globale de client au rôle ADMIN avant l'onboarding /me (étape 11b).
  @PreAuthorize("hasRole('ADMIN')")
  @Operation(summary = "Create a customer")
  public ResponseEntity<CustomerResponse> createCustomer(
      @Valid @RequestBody CreateCustomerRequest request) {
    CustomerResponse customer =
        CustomerDtoMapper.toResponse(customerService.createCustomer(request));
    return ResponseEntity.created(URI.create("/api/customers/" + customer.id())).body(customer);
  }
}
