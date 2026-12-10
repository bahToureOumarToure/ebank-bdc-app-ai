package io.github.bahtoureoumartoure.ebank.service;

import io.github.bahtoureoumartoure.ebank.domain.*;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import io.github.bahtoureoumartoure.ebank.repository.AccountRepository;
import io.github.bahtoureoumartoure.ebank.repository.TransactionRepository;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class EBankService {
  private final AccountRepository accountRepository;
  private final TransactionRepository accountTransactionRepository;

  public EBankService(
      AccountRepository accountRepository, TransactionRepository accountTransactionRepository) {
    this.accountRepository = accountRepository;
    this.accountTransactionRepository = accountTransactionRepository;
  }

  public Account getAccountById(String accountId) throws AccountNotFoundException {
    return accountRepository
        .findById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));
  }

  public List<Account> getAllAccounts() {
    return accountRepository.findAll();
  }

  @Transactional
  public Account saveNewAccount(
      BigDecimal initialBalance, AccountType accountType, String currency, Long customerId) {
    if (initialBalance == null || initialBalance.signum() < 0) {
      throw new NegativeAmountException("The Amount must be zero or positive");
    }

    Account account =
        Account.builder()
            .id(UUID.randomUUID().toString())
            .currency(currency)
            .type(accountType)
            .status(AccountStatus.CREATED)
            .customerId(customerId)
            .createdAt(LocalDateTime.now())
            .balance(initialBalance)
            .build();
    Account savedAccount = accountRepository.save(account);
    if (initialBalance.signum() > 0) {
      AccountTransaction initialCredit =
          AccountTransaction.builder()
              .amount(initialBalance)
              .type(TransactionType.CREDIT)
              .transactionDate(LocalDateTime.now())
              .account(savedAccount)
              .customerId(customerId)
              .build();
      accountTransactionRepository.save(initialCredit);
    }
    return savedAccount;
  }

  @Transactional
  public AccountTransaction credit(String accountId, BigDecimal amount) {
    validatePositiveAmount(amount);
    Account account = getAccountById(accountId);

    account.setBalance(account.getBalance().add(amount));
    Account savedAccount = accountRepository.save(account);
    AccountTransaction accountTransaction =
        AccountTransaction.builder()
            .amount(amount)
            .transactionDate(LocalDateTime.now())
            .type(TransactionType.CREDIT)
            .account(savedAccount)
            .customerId(account.getCustomerId())
            .build();
    return accountTransactionRepository.save(accountTransaction);
  }

  @Transactional
  public AccountTransaction debit(String accountId, BigDecimal amount) {
    validatePositiveAmount(amount);
    Account account = getAccountById(accountId);
    if (account.getBalance().compareTo(amount) < 0) {
      throw new InsufficientBalanceException("Insufficient balance");
    }

    // Vérifier le solde avant l'enregistrement évite toute mutation partielle.
    account.setBalance(account.getBalance().subtract(amount));
    Account savedAccount = accountRepository.save(account);
    AccountTransaction accountTransaction =
        AccountTransaction.builder()
            .amount(amount)
            .transactionDate(LocalDateTime.now())
            .type(TransactionType.DEBIT)
            .account(savedAccount)
            .customerId(account.getCustomerId())
            .build();
    return accountTransactionRepository.save(accountTransaction);
  }

  private void validatePositiveAmount(BigDecimal amount) {
    if (amount == null || amount.signum() <= 0) {
      throw new NegativeAmountException("Amount must be positive");
    }
  }
}
