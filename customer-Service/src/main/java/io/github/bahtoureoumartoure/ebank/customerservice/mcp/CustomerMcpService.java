package io.github.bahtoureoumartoure.ebank.customerservice.mcp;

import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerDtoMapper;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerResponse;
import io.github.bahtoureoumartoure.ebank.customerservice.security.CurrentUserIdentity;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CustomerMcpService {
  private final CustomerService customerService;

  public CustomerMcpService(CustomerService customerService) {
    this.customerService = customerService;
  }

  @McpTool(
      title = "Get my customer profile",
      description = "Returns the authenticated user's customer profile without changing data.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  // Dérive l'identité côté serveur depuis le JWT relayé, sans paramètre choisi par le LLM.
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public CustomerResponse getMyProfile() {
    String userId =
        CurrentUserIdentity.currentUserId(SecurityContextHolder.getContext().getAuthentication());
    return CustomerDtoMapper.toResponse(customerService.getCustomerByUserId(userId));
  }

  @McpTool(
      title = "List customers",
      description = "Returns all customers without changing customer data.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  // Réserve le listing global MCP des clients au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  public List<CustomerResponse> getAllCustomers() {
    return customerService.getAllCustomers().stream().map(CustomerDtoMapper::toResponse).toList();
  }

  @McpTool(
      title = "Get customer by ID",
      description = "Returns a customer by ID without changing customer data.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  @PreAuthorize("hasRole('ADMIN')")
  public CustomerResponse getCustomerById(
      @McpArg(name = "id", description = "The customer ID to retrieve.", required = true) Long id) {
    return CustomerDtoMapper.toResponse(customerService.getCustomerById(id));
  }

  @McpTool(title = "Create customer", description = "Creates a customer from the supplied details.")
  // Réserve la création de client via MCP au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  public CustomerResponse createCustomer(
      @McpArg(name = "customer", description = "The customer's name and email.", required = true)
          CreateCustomerRequest request) {
    return CustomerDtoMapper.toResponse(customerService.createCustomer(request));
  }
}
