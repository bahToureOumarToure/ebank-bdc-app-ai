package io.github.bahtoureoumartoure.ebank.customerservice.rest;

import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerDtoMapper;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerResponse;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.OnboardCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.security.CurrentUserIdentity;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
import io.github.bahtoureoumartoure.ebank.customerservice.service.OnboardingResult;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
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
  // Réserve le listing global de tous les clients au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  @Operation(summary = "List customers")
  public List<CustomerResponse> getAllCustomers() {
    return customerService.getAllCustomers().stream().map(CustomerDtoMapper::toResponse).toList();
  }

  @GetMapping("/me")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  @Operation(summary = "Get the authenticated user's customer profile")
  public CustomerResponse getMyProfile(Authentication authentication) {
    String userId = CurrentUserIdentity.currentUserId(authentication);
    return CustomerDtoMapper.toResponse(customerService.getCustomerByUserId(userId));
  }

  @PostMapping("/me")
  // L'identité userId est toujours extraite du JWT courant, jamais du corps de la requête.
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  @Operation(summary = "Onboard or retrieve the authenticated user's customer profile")
  public ResponseEntity<CustomerResponse> onboardMe(
      @Valid @RequestBody OnboardCustomerRequest request, Authentication authentication) {
    String userId = CurrentUserIdentity.currentUserId(authentication);
    OnboardingResult result = customerService.onboardCustomer(userId, request);
    CustomerResponse response = CustomerDtoMapper.toResponse(result.customer());
    if (result.created()) {
      return ResponseEntity.created(URI.create("/api/customers/me")).body(response);
    }
    return ResponseEntity.ok(response);
  }

  @GetMapping("/{id}")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  @Operation(summary = "Get a customer by id (owner or ADMIN)")
  public CustomerResponse getCustomerById(@PathVariable Long id, Authentication authentication) {
    String userId = CurrentUserIdentity.currentUserId(authentication);
    boolean isAdmin = CurrentUserIdentity.isAdmin(authentication);
    return CustomerDtoMapper.toResponse(customerService.getCustomerForActor(id, userId, isAdmin));
  }

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  @Operation(summary = "Create a customer")
  public ResponseEntity<CustomerResponse> createCustomer(
      @Valid @RequestBody CreateCustomerRequest request) {
    CustomerResponse customer =
        CustomerDtoMapper.toResponse(customerService.createCustomer(request));
    return ResponseEntity.created(URI.create("/api/customers/" + customer.id())).body(customer);
  }
}
