package io.github.bahtoureoumartoure.ebank.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import io.github.bahtoureoumartoure.ebank.domain.*;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import io.github.bahtoureoumartoure.ebank.repository.AccountRepository;
import io.github.bahtoureoumartoure.ebank.repository.TransactionRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EBankServiceTest {
  @Mock private AccountRepository accountRepository;
  @Mock private TransactionRepository transactionRepository;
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
    assertEquals(AccountStatus.CREATED, result.getStatus());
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
  }

  @Test
  void rejectsZeroCreditAmount() {
    assertThrows(NegativeAmountException.class, () -> service.credit("account-1", BigDecimal.ZERO));

    verifyNoInteractions(accountRepository, transactionRepository);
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
    verifyNoInteractions(transactionRepository);
  }

  @Test
  void rejectsNullOrNegativeDebitAmounts() {
    assertThrows(NegativeAmountException.class, () -> service.debit("account-1", null));
    assertThrows(
        NegativeAmountException.class, () -> service.debit("account-1", new BigDecimal("-1")));

    verifyNoInteractions(accountRepository, transactionRepository);
  }

  private Account account(String id, String balance) {
    return Account.builder().id(id).balance(new BigDecimal(balance)).customerId(7L).build();
  }
}
