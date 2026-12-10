package io.github.bahtoureoumartoure.ebank.graphql;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountDtoMapper;
import io.github.bahtoureoumartoure.ebank.dto.AccountGraphQLResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountTransactionGraphQLResponse;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotActiveException;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.CustomerServiceUnavailableException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.InvalidCustomerIdException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import io.github.bahtoureoumartoure.ebank.security.CurrentUserIdentity;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import java.math.BigDecimal;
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
public class AccountGraphQLController {
  private final EBankService ebankService;
  private final CustomerLookupService customerLookupService;

  public AccountGraphQLController(
      EBankService ebankService, CustomerLookupService customerLookupService) {
    this.ebankService = ebankService;
    this.customerLookupService = customerLookupService;
  }

  @QueryMapping
  // Réserve la liste globale de tous les comptes au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  public List<AccountGraphQLResponse> getAllAccounts() {
    return ebankService.getAllAccounts().stream().map(this::toResponse).toList();
  }

  @QueryMapping
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountGraphQLResponse getAccountById(@Argument("id") String accountId) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (CurrentUserIdentity.isAdmin(authentication)) {
      return toResponse(ebankService.getAccountById(accountId));
    }
    AccountCustomerResponse current = customerLookupService.requireCurrentCustomer();
    return AccountDtoMapper.toGraphQLResponse(
        ebankService.getOwnedAccount(accountId, current.id()), current);
  }

  @MutationMapping
  // Réserve les mutations de solde au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  public AccountTransactionGraphQLResponse credit(
      @Argument("accountId") String accountId, @Argument("amount") String amount) {
    return AccountDtoMapper.toGraphQLResponse(ebankService.credit(accountId, parseAmount(amount)));
  }

  @MutationMapping
  @PreAuthorize("hasRole('ADMIN')")
  public AccountTransactionGraphQLResponse debit(
      @Argument("accountId") String accountId, @Argument("amount") String amount) {
    return AccountDtoMapper.toGraphQLResponse(ebankService.debit(accountId, parseAmount(amount)));
  }

  @GraphQlExceptionHandler
  public GraphQLError handleAccessDenied(AccessDeniedException exception) {
    // Traduit l'échec de @PreAuthorize ou de propriété en erreur GraphQL FORBIDDEN standard.
    return error(ErrorType.FORBIDDEN, "Access denied");
  }

  @GraphQlExceptionHandler
  public GraphQLError handleAuthentication(AuthenticationException exception) {
    return error(ErrorType.UNAUTHORIZED, "Authentication required");
  }

  @GraphQlExceptionHandler
  public GraphQLError handleAccountNotFound(AccountNotFoundException exception) {
    return error(ErrorType.NOT_FOUND, exception.getMessage());
  }

  @GraphQlExceptionHandler
  public GraphQLError handleAccountNotActive(AccountNotActiveException exception) {
    return error(ErrorType.BAD_REQUEST, exception.getMessage());
  }

  @GraphQlExceptionHandler
  public GraphQLError handleInsufficientBalance(InsufficientBalanceException exception) {
    return error(ErrorType.BAD_REQUEST, exception.getMessage());
  }

  @GraphQlExceptionHandler
  public GraphQLError handleInvalidAmount(NegativeAmountException exception) {
    return error(ErrorType.BAD_REQUEST, exception.getMessage());
  }

  @GraphQlExceptionHandler
  public GraphQLError handleCustomerNotFound(CustomerNotFoundException exception) {
    return error(ErrorType.NOT_FOUND, exception.getMessage());
  }

  @GraphQlExceptionHandler
  public GraphQLError handleInvalidCustomerId(InvalidCustomerIdException exception) {
    return error(ErrorType.BAD_REQUEST, exception.getMessage());
  }

  @GraphQlExceptionHandler
  public GraphQLError handleCustomerServiceUnavailable(
      CustomerServiceUnavailableException exception) {
    return error(ErrorType.INTERNAL_ERROR, "Customer service is unavailable");
  }

  private AccountGraphQLResponse toResponse(Account account) {
    AccountCustomerResponse customer =
        customerLookupService.findCustomerForRead(account.getCustomerId());
    return AccountDtoMapper.toGraphQLResponse(account, customer);
  }

  private BigDecimal parseAmount(String amount) {
    try {
      return new BigDecimal(amount);
    } catch (NumberFormatException exception) {
      throw new NegativeAmountException("Amount must be a valid decimal string");
    }
  }

  private GraphQLError error(ErrorType errorType, String message) {
    return GraphqlErrorBuilder.newError().errorType(errorType).message(message).build();
  }
}
