package io.github.bahtoureoumartoure.ebank.customerservice.mcp;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Component
public class CustomerMcpService {
    private final CustomerRepository customerRepository;

    public CustomerMcpService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @McpTool(description = "Get all customers")
    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    @McpTool(description = "Get customer by id")
    public Customer getCustomerById(@McpArg(description = "Customer id") Long id) {
        return customerRepository.findById(id).orElseThrow(() -> new RuntimeException("Customer not found"));
    }

    @McpTool(description = "Create customer")
    public Customer createCustomer(@McpArg(description = "Customer") Customer customer) {
        return customerRepository.save(customer);
    }


}