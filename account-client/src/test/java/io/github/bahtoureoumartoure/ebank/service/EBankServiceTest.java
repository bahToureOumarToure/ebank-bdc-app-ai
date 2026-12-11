package io.github.bahtoureoumartoure.ebank.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import io.github.bahtoureoumartoure.ebank.domain.*;
import io.github.bahtoureoumartoure.ebank.event.TransactionCreatedEvent;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotActiveException;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.InvalidTransferException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import io.github.bahtoureoumartoure.ebank.repository.AccountRepository;
import io.github.bahtoureoumartoure.ebank.repository.TransactionRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class EBankServiceTest {
  @Mock private AccountRepository accountRepository;
  @Mock private TransactionRepository transactionRepository;
  @Mock private ApplicationEventPublisher eventPublisher;
  @InjectMocks private EBankService service;

  @Test
  void findsAccountById() {
    Account account = account("account-1", "25.00");
    when(accountRepository.findById("account-1")).thenReturn(Optional.of(account));

    assertSame(account, service.getAccountById("account-1"));
  }

  @Test
  void throwsWhenAccountDoesNotExist() {
    when(accountRepository.findById("missing")).thenReturn(Optional.empty());

    assertThrows(AccountNotFoundException.class, () -> service.getAccountById("missing"));
  }

  @Test
  void returnsAllAccounts() {
    List<Account> accounts = List.of(account("account-1", "25.00"));
    when(accountRepository.findAll()).thenReturn(accounts);

    assertSame(accounts, service.getAllAccounts());
  }

  @Test
  void createsAccountAndInitialCreditTransaction() {
    when(accountRepository.save(any(Account.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(transactionRepository.save(any(AccountTransaction.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Account result =
        service.saveNewAccount(new BigDecimal("100.00"), AccountType.CURRENT_ACCOUNT, "MAD", 7L);

    assertNotNull(result.getId());
    assertNotNull(result.getCreatedAt());
    assertEquals(new BigDecimal("100.00"), result.getBalance());
    assertEquals(AccountStatus.ACTIVATED, result.getStatus());
    verify(transactionRepository).save(any(AccountTransaction.class));
  }

  @Test
  void allowsZeroBalanceWithoutCreatingZeroValueTransaction() {
    when(accountRepository.save(any(Account.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Account result =
        service.saveNewAccount(BigDecimal.ZERO, AccountType.CURRENT_ACCOUNT, "MAD", 7L);

    assertEquals(BigDecimal.ZERO, result.getBalance());
    verifyNoInteractions(transactionRepository);
  }

  @Test
  void rejectsNegativeOrMissingInitialBalance() {
    assertThrows(
        NegativeAmountException.class,
        () -> service.saveNewAccount(new BigDecimal("-1"), AccountType.CURRENT_ACCOUNT, "MAD", 7L));
    assertThrows(
        NegativeAmountException.class,
        () -> service.saveNewAccount(null, AccountType.CURRENT_ACCOUNT, "MAD", 7L));
    verifyNoInteractions(accountRepository, transactionRepository);
  }

  @Test
  void requestsSelfServiceAccountOpeningInPendingStatusAndUpdatesStatus() {
    when(accountRepository.save(any(Account.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Account pending =
        service.requestAccountOpening(AccountType.SAVING_ACCOUNT, " mad ", 7L, "sub-7");

    assertEquals(AccountStatus.PENDING, pending.getStatus());
    assertEquals(BigDecimal.ZERO, pending.getBalance());
    assertEquals("MAD", pending.getCurrency());
    assertEquals(7L, pending.getCustomerId());
    verifyNoInteractions(transactionRepository);

    when(accountRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
    Account activated =
        service.updateAccountStatus(pending.getId(), AccountStatus.ACTIVATED, "admin-1");
    assertEquals(AccountStatus.ACTIVATED, activated.getStatus());
    assertThrows(
        IllegalArgumentException.class,
        () -> service.updateAccountStatus(pending.getId(), null, "admin-1"));
  }

  @Test
  void enforcesCustomerOwnershipOnAccountReadsTransactionsAndMutations() {
    Account foreignAccount = account("foreign-1", "100.00", AccountStatus.ACTIVATED, "MAD", 99L);
    Account ownedAccount = account("owned-1", "50.00", AccountStatus.ACTIVATED, "MAD", 7L);
    when(accountRepository.findByCustomerId(7L)).thenReturn(List.of(ownedAccount));
    when(accountRepository.findById("foreign-1")).thenReturn(Optional.of(foreignAccount));
    when(accountRepository.findById("owned-1")).thenReturn(Optional.of(ownedAccount));
    when(transactionRepository.findByAccountIdOrderByTransactionDateDesc("owned-1"))
        .thenReturn(List.of());

    assertEquals(1, service.getAccountsForCustomer(7L).size());
    assertThrows(AccessDeniedException.class, () -> service.getAccountsForCustomer(0L));

    assertSame(ownedAccount, service.getOwnedAccount("owned-1", 7L));
    assertTrue(service.getOwnedAccountTransactions("owned-1", 7L).isEmpty());

    assertThrows(AccessDeniedException.class, () -> service.getOwnedAccount("foreign-1", 7L));
    assertThrows(
        AccessDeniedException.class, () -> service.getOwnedAccountTransactions("foreign-1", 7L));
    assertThrows(
        AccessDeniedException.class,
        () -> service.creditOwnedAccount("foreign-1", new BigDecimal("10.00"), 7L, "sub-7"));
    assertThrows(
        AccessDeniedException.class,
        () -> service.debitOwnedAccount("foreign-1", new BigDecimal("10.00"), 7L, "sub-7"));
    verify(accountRepository, never()).save(any(Account.class));
  }

  @Test
  void rejectsOperationsOnPendingSuspendedOrBlockedAccounts() {
    Account pending = account("pending-1", "100.00", AccountStatus.PENDING, "MAD", 7L);
    Account suspended = account("suspended-1", "100.00", AccountStatus.SUSPENDED, "MAD", 7L);
    when(accountRepository.findById("pending-1")).thenReturn(Optional.of(pending));
    when(accountRepository.findById("suspended-1")).thenReturn(Optional.of(suspended));

    assertThrows(
        AccountNotActiveException.class,
        () -> service.credit("pending-1", new BigDecimal("10.00"), "sub-7"));
    assertThrows(
        AccountNotActiveException.class,
        () -> service.debit("suspended-1", new BigDecimal("10.00"), "sub-7"));
    verify(accountRepository, never()).save(any(Account.class));
    verifyNoInteractions(transactionRepository, eventPublisher);
  }

  @Test
  void transfersFundsBetweenActiveOwnedSourceAndSameCurrencyDestination() {
    Account source = account("src-1", "100.00", AccountStatus.ACTIVATED, "MAD", 7L);
    Account destination = account("dst-1", "20.00", AccountStatus.ACTIVATED, "MAD", 8L);
    when(accountRepository.findById("src-1")).thenReturn(Optional.of(source));
    when(accountRepository.findById("dst-1")).thenReturn(Optional.of(destination));
    when(accountRepository.save(any(Account.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(transactionRepository.save(any(AccountTransaction.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    TransferResult result =
        service.transferOwnedAccount("src-1", "dst-1", new BigDecimal("35.00"), 7L, "sub-7");

    assertEquals(new BigDecimal("65.00"), source.getBalance());
    assertEquals(new BigDecimal("55.00"), destination.getBalance());
    assertEquals(TransactionType.DEBIT, result.debitTransaction().getType());
    assertEquals(TransactionType.CREDIT, result.creditTransaction().getType());

    ArgumentCaptor<TransactionCreatedEvent> eventCaptor =
        ArgumentCaptor.forClass(TransactionCreatedEvent.class);
    verify(eventPublisher, times(2)).publishEvent(eventCaptor.capture());
    List<TransactionCreatedEvent> published = eventCaptor.getAllValues();
    assertEquals("DEBIT", published.get(0).transactionType());
    assertEquals("src-1", published.get(0).accountId());
    assertEquals(1, published.get(0).schemaVersion());
    assertEquals("CREDIT", published.get(1).transactionType());
    assertEquals("dst-1", published.get(1).accountId());
    assertEquals("sub-7", published.get(1).actorId());

    assertThrows(
        InvalidTransferException.class,
        () -> service.transferOwnedAccount("src-1", "src-1", new BigDecimal("5.00"), 7L, "sub-7"));

    Account eurDestination = account("dst-eur", "20.00", AccountStatus.ACTIVATED, "EUR", 8L);
    when(accountRepository.findById("dst-eur")).thenReturn(Optional.of(eurDestination));
    assertThrows(
        InvalidTransferException.class,
        () ->
            service.transferOwnedAccount("src-1", "dst-eur", new BigDecimal("5.00"), 7L, "sub-7"));
  }

  @Test
  void creditUpdatesBalanceAndPersistsOneTransaction() {
    Account account = account("account-1", "25.00");
    when(accountRepository.findById("account-1")).thenReturn(Optional.of(account));
    when(accountRepository.save(any(Account.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(transactionRepository.save(any(AccountTransaction.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    AccountTransaction result = service.credit("account-1", new BigDecimal("5.50"));

    assertEquals(new BigDecimal("30.50"), account.getBalance());
    assertEquals(new BigDecimal("5.50"), result.getAmount());
    assertEquals(TransactionType.CREDIT, result.getType());
    verify(accountRepository, times(1)).save(account);
    verify(transactionRepository, times(1)).save(any(AccountTransaction.class));
    ArgumentCaptor<TransactionCreatedEvent> captor =
        ArgumentCaptor.forClass(TransactionCreatedEvent.class);
    verify(eventPublisher).publishEvent(captor.capture());
    assertEquals("CREDIT", captor.getValue().transactionType());
    assertEquals(new BigDecimal("30.50"), captor.getValue().balanceAfter());
  }

  @Test
  void rejectsZeroCreditAmount() {
    assertThrows(NegativeAmountException.class, () -> service.credit("account-1", BigDecimal.ZERO));

    verifyNoInteractions(accountRepository, transactionRepository, eventPublisher);
  }

  @Test
  void debitUpdatesBalanceAndPersistsOneTransaction() {
    Account account = account("account-1", "25.00");
    when(accountRepository.findById("account-1")).thenReturn(Optional.of(account));
    when(accountRepository.save(any(Account.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(transactionRepository.save(any(AccountTransaction.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    AccountTransaction result = service.debit("account-1", new BigDecimal("5.50"));

    assertEquals(new BigDecimal("19.50"), account.getBalance());
    assertEquals(new BigDecimal("5.50"), result.getAmount());
    assertEquals(TransactionType.DEBIT, result.getType());
    verify(accountRepository, times(1)).save(account);
    verify(transactionRepository, times(1)).save(any(AccountTransaction.class));
    ArgumentCaptor<TransactionCreatedEvent> captor =
        ArgumentCaptor.forClass(TransactionCreatedEvent.class);
    verify(eventPublisher).publishEvent(captor.capture());
    assertEquals("DEBIT", captor.getValue().transactionType());
    assertEquals(new BigDecimal("19.50"), captor.getValue().balanceAfter());
  }

  @Test
  void insufficientFundsLeaveAccountAndRepositoriesUnchanged() {
    Account account = account("account-1", "5.00");
    when(accountRepository.findById("account-1")).thenReturn(Optional.of(account));

    assertThrows(
        InsufficientBalanceException.class,
        () -> service.debit("account-1", new BigDecimal("5.01")));

    assertEquals(new BigDecimal("5.00"), account.getBalance());
    verify(accountRepository, never()).save(any(Account.class));
    verifyNoInteractions(transactionRepository, eventPublisher);
  }

  @Test
  void rejectsNullOrNegativeDebitAmounts() {
    assertThrows(NegativeAmountException.class, () -> service.debit("account-1", null));
    assertThrows(
        NegativeAmountException.class, () -> service.debit("account-1", new BigDecimal("-1")));

    verifyNoInteractions(accountRepository, transactionRepository, eventPublisher);
  }

  private Account account(String id, String balance) {
    return account(id, balance, AccountStatus.ACTIVATED, "MAD", 7L);
  }

  private Account account(
      String id, String balance, AccountStatus status, String currency, Long customerId) {
    return Account.builder()
        .id(id)
        .balance(new BigDecimal(balance))
        .status(status)
        .currency(currency)
        .customerId(customerId)
        .build();
  }
}
