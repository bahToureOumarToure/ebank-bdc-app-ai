package io.github.bahtoureoumartoure.ebank.grpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountStatus;
import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.domain.TransactionType;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.grpc.proto.AccountOperationRequest;
import io.github.bahtoureoumartoure.ebank.grpc.proto.AccountResponse;
import io.github.bahtoureoumartoure.ebank.grpc.proto.AccountTransactionResponse;
import io.github.bahtoureoumartoure.ebank.grpc.proto.GetAccountRequest;
import io.github.bahtoureoumartoure.ebank.grpc.proto.ListAccountsRequest;
import io.github.bahtoureoumartoure.ebank.grpc.proto.ListAccountsResponse;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class AccountGrpcServiceTest {
  private final EBankService ebankService = org.mockito.Mockito.mock(EBankService.class);
  private final CustomerLookupService customerLookupService =
      org.mockito.Mockito.mock(CustomerLookupService.class);
  private final AccountGrpcService accountGrpcService =
      new AccountGrpcService(ebankService, customerLookupService);

  @Test
  void getAccountReturnsDtoWithCustomerDetails() {
    when(ebankService.getAccountById("account-1")).thenReturn(account());
    when(customerLookupService.findCustomerForRead(7L))
        .thenReturn(new AccountCustomerResponse(7L, "Amina", "amina@example.com"));
    RecordingObserver<AccountResponse> observer = new RecordingObserver<>();

    accountGrpcService.getAccount(
        GetAccountRequest.newBuilder().setId("account-1").build(), observer);

    assertTrue(observer.completed);
    assertEquals("account-1", observer.value.getId());
    assertEquals("12.5000", observer.value.getBalance());
    assertEquals("Amina", observer.value.getCustomer().getName());
  }

  @Test
  void listAccountsReturnsMappedAccountDtos() {
    when(ebankService.getAllAccounts()).thenReturn(List.of(account()));
    when(customerLookupService.findCustomerForRead(7L))
        .thenReturn(new AccountCustomerResponse(7L, "Amina", "amina@example.com"));
    RecordingObserver<ListAccountsResponse> observer = new RecordingObserver<>();

    accountGrpcService.listAccounts(ListAccountsRequest.getDefaultInstance(), observer);

    assertTrue(observer.completed);
    assertEquals(1, observer.value.getAccountsCount());
    assertEquals("account-1", observer.value.getAccounts(0).getId());
  }

  @Test
  void creditPreservesDecimalPrecision() {
    when(ebankService.credit("account-1", new BigDecimal("10.2500"))).thenReturn(transaction());
    RecordingObserver<AccountTransactionResponse> observer = new RecordingObserver<>();

    accountGrpcService.credit(operation("10.2500"), observer);

    assertTrue(observer.completed);
    assertEquals("10.2500", observer.value.getAmount());
    verify(ebankService).credit("account-1", new BigDecimal("10.2500"));
  }

  @Test
  void debitMapsInsufficientBalanceToFailedPrecondition() {
    when(ebankService.debit("account-1", new BigDecimal("12.00")))
        .thenThrow(new InsufficientBalanceException("Insufficient balance"));
    RecordingObserver<AccountTransactionResponse> observer = new RecordingObserver<>();

    accountGrpcService.debit(operation("12.00"), observer);

    assertEquals(Status.Code.FAILED_PRECONDITION, Status.fromThrowable(observer.error).getCode());
  }

  @Test
  void rejectsInvalidDecimalAmountsWithoutCallingService() {
    RecordingObserver<AccountTransactionResponse> observer = new RecordingObserver<>();

    accountGrpcService.credit(operation("not-a-number"), observer);

    assertEquals(Status.Code.INVALID_ARGUMENT, Status.fromThrowable(observer.error).getCode());
    verifyNoInteractions(ebankService);
  }

  @Test
  void mapsMissingAccountToNotFound() {
    when(ebankService.getAccountById("missing"))
        .thenThrow(new AccountNotFoundException("Account not found"));
    RecordingObserver<AccountResponse> observer = new RecordingObserver<>();

    accountGrpcService.getAccount(
        GetAccountRequest.newBuilder().setId("missing").build(), observer);

    assertEquals(Status.Code.NOT_FOUND, Status.fromThrowable(observer.error).getCode());
  }

  private Account account() {
    return Account.builder()
        .id("account-1")
        .createdAt(LocalDateTime.parse("2026-01-02T03:04:05"))
        .balance(new BigDecimal("12.5000"))
        .type(AccountType.CURRENT_ACCOUNT)
        .status(AccountStatus.CREATED)
        .currency("MAD")
        .customerId(7L)
        .build();
  }

  private AccountTransaction transaction() {
    return AccountTransaction.builder()
        .id(21L)
        .transactionDate(LocalDateTime.parse("2026-01-02T03:04:05"))
        .amount(new BigDecimal("10.2500"))
        .type(TransactionType.CREDIT)
        .account(account())
        .customerId(7L)
        .build();
  }

  private AccountOperationRequest operation(String amount) {
    return AccountOperationRequest.newBuilder().setAccountId("account-1").setAmount(amount).build();
  }

  private static class RecordingObserver<T> implements StreamObserver<T> {
    private T value;
    private Throwable error;
    private boolean completed;

    @Override
    public void onNext(T value) {
      this.value = value;
    }

    @Override
    public void onError(Throwable error) {
      this.error = error;
    }

    @Override
    public void onCompleted() {
      completed = true;
    }
  }
}
