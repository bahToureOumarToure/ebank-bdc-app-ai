package io.github.bahtoureoumartoure.ebank.customerservice.mcp;

import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerDtoMapper;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerResponse;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

@Component
public class CustomerMcpService {
  private final CustomerService customerService;

  public CustomerMcpService(CustomerService customerService) {
    this.customerService = customerService;
  }

  @McpTool(description = "Get all customers")
  public List<CustomerResponse> getAllCustomers() {
    return customerService.getAllCustomers().stream().map(CustomerDtoMapper::toResponse).toList();
  }

  @McpTool(description = "Get customer by id")
  public CustomerResponse getCustomerById(@McpArg(description = "Customer id") Long id) {
    return CustomerDtoMapper.toResponse(customerService.getCustomerById(id));
  }

  @McpTool(description = "Create customer")
  public CustomerResponse createCustomer(
      @McpArg(description = "Customer details") CreateCustomerRequest request) {
    return CustomerDtoMapper.toResponse(customerService.createCustomer(request));
  }
}
