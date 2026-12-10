package io.github.bahtoureoumartoure.ebank.service;

import io.github.bahtoureoumartoure.ebank.domain.*;
import io.github.bahtoureoumartoure.ebank.event.TransactionCreatedEvent;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotActiveException;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.InvalidTransferException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import io.github.bahtoureoumartoure.ebank.repository.AccountRepository;
import io.github.bahtoureoumartoure.ebank.repository.TransactionRepository;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class EBankService {
  private static final Logger AUDIT_LOGGER = LoggerFactory.getLogger(EBankService.class);

  private final AccountRepository accountRepository;
  private final TransactionRepository accountTransactionRepository;
  private final ApplicationEventPublisher eventPublisher;

  public EBankService(
      AccountRepository accountRepository, TransactionRepository accountTransactionRepository) {
    this(accountRepository, accountTransactionRepository, event -> {});
  }

  @Autowired
  public EBankService(
      AccountRepository accountRepository,
      TransactionRepository accountTransactionRepository,
      ApplicationEventPublisher eventPublisher) {
    this.accountRepository = accountRepository;
    this.accountTransactionRepository = accountTransactionRepository;
    this.eventPublisher = eventPublisher;
  }

  public Account getAccountById(String accountId) throws AccountNotFoundException {
    return accountRepository
        .findById(accountId)
        .orElseThrow(() -> new AccountNotFoundException("Account not found"));
  }

  public List<Account> getAllAccounts() {
    return accountRepository.findAll();
  }

  public List<Account> getAccountsForCustomer(Long customerId) {
    if (customerId == null || customerId <= 0) {
      throw new AccessDeniedException("Authenticated customer profile is invalid");
    }
    return accountRepository.findByCustomerId(customerId);
  }

  public Account getOwnedAccount(String accountId, Long currentCustomerId) {
    Account account = getAccountById(accountId);
    // Empêche tout utilisateur non admin d'accéder au compte d'un autre client.
    if (currentCustomerId == null || !Objects.equals(account.getCustomerId(), currentCustomerId)) {
      throw new AccessDeniedException("Account does not belong to the authenticated customer");
    }
    return account;
  }

  public List<AccountTransaction> getAccountTransactions(String accountId) {
    getAccountById(accountId);
    return accountTransactionRepository.findByAccountIdOrderByTransactionDateDesc(accountId);
  }

  public List<AccountTransaction> getOwnedAccountTransactions(
      String accountId, Long currentCustomerId) {
    getOwnedAccount(accountId, currentCustomerId);
    return accountTransactionRepository.findByAccountIdOrderByTransactionDateDesc(accountId);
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
            // Les comptes créés par l'admin ou amorcés au démarrage sont immédiatement actifs.
            .status(AccountStatus.ACTIVATED)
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
    audit("system", "CREATE_ACCOUNT", savedAccount.getId(), initialBalance);
    return savedAccount;
  }

  @Transactional
  public Account requestAccountOpening(
      AccountType accountType, String currency, Long currentCustomerId, String actorId) {
    if (currentCustomerId == null || currentCustomerId <= 0) {
      throw new AccessDeniedException("Authenticated customer profile is missing");
    }
    Account account =
        Account.builder()
            .id(UUID.randomUUID().toString())
            .currency(currency.trim().toUpperCase(Locale.ROOT))
            .type(accountType)
            // Une demande d'ouverture self-service démarre en attente de validation ADMIN.
            .status(AccountStatus.PENDING)
            .customerId(currentCustomerId)
            .createdAt(LocalDateTime.now())
            .balance(BigDecimal.ZERO)
            .build();
    Account savedAccount = accountRepository.save(account);
    audit(actorId, "OPEN_MY_ACCOUNT_PENDING", savedAccount.getId(), BigDecimal.ZERO);
    return savedAccount;
  }

  @Transactional
  public Account updateAccountStatus(String accountId, AccountStatus newStatus, String actorId) {
    if (newStatus == null) {
      throw new IllegalArgumentException("Status must not be null");
    }
    Account account = getAccountById(accountId);
    AccountStatus previousStatus = account.getStatus();
    account.setStatus(newStatus);
    Account updated = accountRepository.save(account);
    AUDIT_LOGGER.info(
        "AUDIT timestamp={} actor={} action=UPDATE_STATUS accountId={} transition={}->{}",
        Instant.now(),
        sanitizeForLog(actorId),
        sanitizeForLog(updated.getId()),
        previousStatus,
        newStatus);
    return updated;
  }

  @Transactional
  public AccountTransaction credit(String accountId, BigDecimal amount) {
    return credit(accountId, amount, "system");
  }

  @Transactional
  public AccountTransaction credit(String accountId, BigDecimal amount, String actorId) {
    validatePositiveAmount(amount);
    Account account = getAccountById(accountId);
    return applyCredit(account, amount, actorId);
  }

  @Transactional
  public AccountTransaction creditOwnedAccount(
      String accountId, BigDecimal amount, Long currentCustomerId, String actorId) {
    validatePositiveAmount(amount);
    Account account = getOwnedAccount(accountId, currentCustomerId);
    return applyCredit(account, amount, actorId);
  }

  @Transactional
  public AccountTransaction debit(String accountId, BigDecimal amount) {
    return debit(accountId, amount, "system");
  }

  @Transactional
  public AccountTransaction debit(String accountId, BigDecimal amount, String actorId) {
    validatePositiveAmount(amount);
    Account account = getAccountById(accountId);
    return applyDebit(account, amount, actorId);
  }

  @Transactional
  public AccountTransaction debitOwnedAccount(
      String accountId, BigDecimal amount, Long currentCustomerId, String actorId) {
    validatePositiveAmount(amount);
    Account account = getOwnedAccount(accountId, currentCustomerId);
    return applyDebit(account, amount, actorId);
  }

  @Transactional
  public TransferResult transferOwnedAccount(
      String sourceAccountId,
      String destinationAccountId,
      BigDecimal amount,
      Long currentCustomerId,
      String actorId) {
    validatePositiveAmount(amount);
    if (destinationAccountId == null
        || destinationAccountId.isBlank()
        || Objects.equals(sourceAccountId, destinationAccountId)) {
      throw new InvalidTransferException("Destination account must be a different valid account");
    }

    Account sourceAccount = getOwnedAccount(sourceAccountId, currentCustomerId);
    Account destinationAccount = getAccountById(destinationAccountId);
    requireActiveAccount(sourceAccount);
    requireActiveAccount(destinationAccount);

    if (sourceAccount.getCurrency() == null
        || destinationAccount.getCurrency() == null
        || !sourceAccount.getCurrency().equalsIgnoreCase(destinationAccount.getCurrency())) {
      throw new InvalidTransferException("Source and destination accounts must share currency");
    }

    AccountTransaction debitTransaction = applyDebit(sourceAccount, amount, actorId);
    AccountTransaction creditTransaction = applyCredit(destinationAccount, amount, actorId);
    audit(actorId, "TRANSFER", sourceAccount.getId() + "->" + destinationAccount.getId(), amount);
    return new TransferResult(debitTransaction, creditTransaction);
  }

  private AccountTransaction applyCredit(Account account, BigDecimal amount, String actorId) {
    requireActiveAccount(account);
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
    AccountTransaction saved = accountTransactionRepository.save(accountTransaction);
    audit(actorId, "CREDIT", savedAccount.getId(), amount);
    // Publie l'événement applicatif pris en charge après le commit SQL par Kafka.
    eventPublisher.publishEvent(TransactionCreatedEvent.from(saved, savedAccount, actorId));
    return saved;
  }

  private AccountTransaction applyDebit(Account account, BigDecimal amount, String actorId) {
    requireActiveAccount(account);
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
    AccountTransaction saved = accountTransactionRepository.save(accountTransaction);
    audit(actorId, "DEBIT", savedAccount.getId(), amount);
    eventPublisher.publishEvent(TransactionCreatedEvent.from(saved, savedAccount, actorId));
    return saved;
  }

  private void requireActiveAccount(Account account) {
    // Aucune opération financière n'est autorisée tant que le compte n'est pas ACTIVATED.
    if (account.getStatus() != AccountStatus.ACTIVATED) {
      throw new AccountNotActiveException(
          "Account must be ACTIVATED to perform balance operations");
    }
  }

  private void validatePositiveAmount(BigDecimal amount) {
    if (amount == null || amount.signum() <= 0) {
      throw new NegativeAmountException("Amount must be positive");
    }
  }

  private void audit(String actorId, String action, String accountId, BigDecimal amount) {
    AUDIT_LOGGER.info(
        "AUDIT timestamp={} actor={} action={} accountId={} amount={}",
        Instant.now(),
        sanitizeForLog(actorId),
        sanitizeForLog(action),
        sanitizeForLog(accountId),
        amount);
  }

  private static String sanitizeForLog(String value) {
    return value == null ? "unknown" : value.replaceAll("[\\r\\n\\t]", "_");
  }
}
