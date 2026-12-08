package io.github.bahtoureoumartoure.ebank.graphql;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountDtoMapper;
import io.github.bahtoureoumartoure.ebank.dto.AccountGraphQLResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountTransactionGraphQLResponse;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.CustomerServiceUnavailableException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.InvalidCustomerIdException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.execution.ErrorType;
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
  public List<AccountGraphQLResponse> getAllAccounts() {
    return ebankService.getAllAccounts().stream().map(this::toResponse).toList();
  }

  @QueryMapping
  public AccountGraphQLResponse getAccountById(@Argument("id") String accountId) {
    return toResponse(ebankService.getAccountById(accountId));
  }

  @MutationMapping
  public AccountTransactionGraphQLResponse credit(
      @Argument("accountId") String accountId, @Argument("amount") String amount) {
    return AccountDtoMapper.toGraphQLResponse(ebankService.credit(accountId, parseAmount(amount)));
  }

  @MutationMapping
  public AccountTransactionGraphQLResponse debit(
      @Argument("accountId") String accountId, @Argument("amount") String amount) {
    return AccountDtoMapper.toGraphQLResponse(ebankService.debit(accountId, parseAmount(amount)));
  }

  @GraphQlExceptionHandler
  public GraphQLError handleAccountNotFound(AccountNotFoundException exception) {
    return error(ErrorType.NOT_FOUND, exception.getMessage());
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
