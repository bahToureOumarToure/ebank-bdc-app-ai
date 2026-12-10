package io.github.bahtoureoumartoure.ebank.customerservice.graphql;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerDtoMapper;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CustomerResponse;
import io.github.bahtoureoumartoure.ebank.customerservice.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.customerservice.security.CurrentUserIdentity;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;

@Controller
public class CustomerGraphQLController {
  private final CustomerService customerService;

  public CustomerGraphQLController(CustomerService customerService) {
    this.customerService = customerService;
  }

  @QueryMapping
  // Réserve le listing global de tous les clients au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  public List<CustomerResponse> getAllCustomers() {
    return customerService.getAllCustomers().stream().map(CustomerDtoMapper::toResponse).toList();
  }

  @QueryMapping
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public CustomerResponse getCustomerById(@Argument Long id) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    String userId = CurrentUserIdentity.currentUserId(authentication);
    boolean isAdmin = CurrentUserIdentity.isAdmin(authentication);
    return CustomerDtoMapper.toResponse(customerService.getCustomerForActor(id, userId, isAdmin));
  }

  @MutationMapping
  // Réserve la création de client via GraphQL au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  public CustomerResponse saveCustomer(@Argument("customer") @Valid CreateCustomerRequest request) {
    return CustomerDtoMapper.toResponse(customerService.createCustomer(request));
  }

  @GraphQlExceptionHandler
  public GraphQLError handleAccessDenied(AccessDeniedException exception) {
    // Traduit le refus @PreAuthorize en erreur GraphQL FORBIDDEN.
    return GraphqlErrorBuilder.newError()
        .errorType(ErrorType.FORBIDDEN)
        .message("Access denied")
        .build();
  }

  @GraphQlExceptionHandler
  public GraphQLError handleAuthentication(AuthenticationException exception) {
    return GraphqlErrorBuilder.newError()
        .errorType(ErrorType.UNAUTHORIZED)
        .message("Authentication required")
        .build();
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
