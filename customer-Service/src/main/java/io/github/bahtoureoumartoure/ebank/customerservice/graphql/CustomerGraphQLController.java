package io.github.bahtoureoumartoure.ebank.customerservice.graphql;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerDtoMapper;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerResponse;
import io.github.bahtoureoumartoure.ebank.customerservice.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Controller;

@Controller
public class CustomerGraphQLController {
  private final CustomerService customerService;

  public CustomerGraphQLController(CustomerService customerService) {
    this.customerService = customerService;
  }

  @QueryMapping
  public List<CustomerResponse> getAllCustomers() {
    return customerService.getAllCustomers().stream().map(CustomerDtoMapper::toResponse).toList();
  }

  @QueryMapping
  public CustomerResponse getCustomerById(@Argument Long id) {
    return CustomerDtoMapper.toResponse(customerService.getCustomerById(id));
  }

  @MutationMapping
  public CustomerResponse saveCustomer(@Argument("customer") @Valid CreateCustomerRequest request) {
    return CustomerDtoMapper.toResponse(customerService.createCustomer(request));
  }

  @GraphQlExceptionHandler
  public GraphQLError handleCustomerNotFound(CustomerNotFoundException exception) {
    return GraphqlErrorBuilder.newError()
        .errorType(ErrorType.NOT_FOUND)
        .message(exception.getMessage())
        .build();
  }

  @GraphQlExceptionHandler
  public GraphQLError handleInvalidCustomer(ConstraintViolationException exception) {
    return GraphqlErrorBuilder.newError()
        .errorType(ErrorType.BAD_REQUEST)
        .message("Customer input is invalid")
        .build();
  }
}
