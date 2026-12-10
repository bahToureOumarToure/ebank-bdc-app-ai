package io.github.bahtoureoumartoure.ebank.grpc;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotActiveException;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import io.github.bahtoureoumartoure.ebank.grpc.proto.AccountOperationRequest;
import io.github.bahtoureoumartoure.ebank.grpc.proto.AccountResponse;
import io.github.bahtoureoumartoure.ebank.grpc.proto.AccountServiceGrpc;
import io.github.bahtoureoumartoure.ebank.grpc.proto.AccountTransactionResponse;
import io.github.bahtoureoumartoure.ebank.grpc.proto.CustomerResponse;
import io.github.bahtoureoumartoure.ebank.grpc.proto.GetAccountRequest;
import io.github.bahtoureoumartoure.ebank.grpc.proto.ListAccountsRequest;
import io.github.bahtoureoumartoure.ebank.grpc.proto.ListAccountsResponse;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.security.access.prepost.PreAuthorize;

@GrpcService
public class AccountGrpcService extends AccountServiceGrpc.AccountServiceImplBase {
  private final EBankService ebankService;
  private final CustomerLookupService customerLookupService;

  public AccountGrpcService(
      EBankService ebankService, CustomerLookupService customerLookupService) {
    this.ebankService = ebankService;
    this.customerLookupService = customerLookupService;
  }

  @Override
  // Réserve les endpoints gRPC internes au rôle ADMIN (le self-service USER passe par /me).
  @PreAuthorize("hasRole('ADMIN')")
  public void getAccount(
      GetAccountRequest request, StreamObserver<AccountResponse> responseObserver) {
    try {
      responseObserver.onNext(toResponse(ebankService.getAccountById(request.getId())));
      responseObserver.onCompleted();
    } catch (AccountNotFoundException exception) {
      responseObserver.onError(
          Status.NOT_FOUND.withDescription(exception.getMessage()).asRuntimeException());
    }
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public void listAccounts(
      ListAccountsRequest request, StreamObserver<ListAccountsResponse> responseObserver) {
    List<AccountResponse> accounts =
        ebankService.getAllAccounts().stream().map(this::toResponse).toList();
    responseObserver.onNext(ListAccountsResponse.newBuilder().addAllAccounts(accounts).build());
    responseObserver.onCompleted();
  }

  @Override
  // Réserve les opérations gRPC modifiant un solde au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  public void credit(
      AccountOperationRequest request,
      StreamObserver<AccountTransactionResponse> responseObserver) {
    runOperation(request, responseObserver, true);
  }

  @Override
  @PreAuthorize("hasRole('ADMIN')")
  public void debit(
      AccountOperationRequest request,
      StreamObserver<AccountTransactionResponse> responseObserver) {
    runOperation(request, responseObserver, false);
  }

  private void runOperation(
      AccountOperationRequest request,
      StreamObserver<AccountTransactionResponse> responseObserver,
      boolean credit) {
    try {
      BigDecimal amount = parseAmount(request.getAmount());
      AccountTransaction transaction =
          credit
              ? ebankService.credit(request.getAccountId(), amount)
              : ebankService.debit(request.getAccountId(), amount);
      responseObserver.onNext(toResponse(transaction));
      responseObserver.onCompleted();
    } catch (AccountNotFoundException exception) {
      responseObserver.onError(
          Status.NOT_FOUND.withDescription(exception.getMessage()).asRuntimeException());
    } catch (NegativeAmountException exception) {
      responseObserver.onError(
          Status.INVALID_ARGUMENT.withDescription(exception.getMessage()).asRuntimeException());
    } catch (InsufficientBalanceException | AccountNotActiveException exception) {
      responseObserver.onError(
          Status.FAILED_PRECONDITION.withDescription(exception.getMessage()).asRuntimeException());
    }
  }

  private AccountResponse toResponse(Account account) {
    AccountCustomerResponse customer =
        customerLookupService.findCustomerForRead(account.getCustomerId());
    return AccountResponse.newBuilder()
        .setId(account.getId())
        .setCreatedAt(account.getCreatedAt().toString())
        .setBalance(account.getBalance().toPlainString())
        .setType(account.getType().name())
        .setStatus(account.getStatus().name())
        .setCurrency(account.getCurrency())
        .setCustomerId(account.getCustomerId())
        .setCustomer(toCustomerResponse(customer))
        .build();
  }

  private CustomerResponse toCustomerResponse(AccountCustomerResponse customer) {
    CustomerResponse.Builder response =
        CustomerResponse.newBuilder()
            .setId(customer.id())
            .setName(customer.name() == null ? "" : customer.name());
    if (customer.email() != null) {
      response.setEmail(customer.email());
    }
    return response.build();
  }

  private AccountTransactionResponse toResponse(AccountTransaction transaction) {
    return AccountTransactionResponse.newBuilder()
        .setId(transaction.getId())
        .setTransactionDate(transaction.getTransactionDate().toString())
        .setAmount(transaction.getAmount().toPlainString())
        .setType(transaction.getType().name())
        .setAccountId(transaction.getAccount().getId())
        .setCustomerId(transaction.getCustomerId())
        .build();
  }

  private BigDecimal parseAmount(String amount) {
    try {
      return new BigDecimal(amount);
    } catch (NumberFormatException exception) {
      throw new NegativeAmountException("Amount must be a valid decimal string");
    }
  }
}
