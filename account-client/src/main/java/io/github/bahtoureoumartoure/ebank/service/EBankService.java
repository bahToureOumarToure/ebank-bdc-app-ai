package io.github.bahtoureoumartoure.ebank.service;

import io.github.bahtoureoumartoure.ebank.domain.*;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.exception.InsufficientBalanceException;
import io.github.bahtoureoumartoure.ebank.exception.NegativeAmountException;
import io.github.bahtoureoumartoure.ebank.repository.AccountRepository;
import io.github.bahtoureoumartoure.ebank.repository.TransactionRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service


/*
       CQRS (Command Query Responsibility Segregation) :
  dans les bonne pattern on separe les ecriture par les ecirteur dans des classe separe
 */
public class EBankService {
    private AccountRepository accountRepository;
    private TransactionRepository accountTransactionRepository;

    public EBankService(AccountRepository accountRepository, TransactionRepository accountTransactionRepository) {
        this.accountRepository = accountRepository;
        this.accountTransactionRepository = accountTransactionRepository;
    }

    public Account getAccountById(String accountId) throws AccountNotFoundException {
        Account account = accountRepository.findById(accountId).orElseThrow(
                () -> new AccountNotFoundException("Account not found"));
        return account;
    }

    public List<Account> getAllAccounts() {
        return accountRepository.findAll();
    }

    @Transactional
    public Account saveNewAccount(double initialeBalance, AccountType accountType, String courrency, Long customerId) {
        if (initialeBalance < 0)

            throw new NegativeAmountException("The Amount should be Positive");
        Account account = Account.builder()
                .id(UUID.randomUUID().toString())
                .currency(courrency)
                .type(accountType)
                .status(AcountStatut.CREATED)
                .customerId(customerId)
                .createdAte(LocalDateTime.now())
                .balance(initialeBalance)
                .build();
        Account savedAcount = accountRepository.save(account);
        AccountTransaction accountTransaction = AccountTransaction.builder()
                .amount(initialeBalance)
                .type(TransactionType.CREDIT)
                .transactionDate(LocalDateTime.now())
                .account(savedAcount)
                .build();
        accountTransactionRepository.save(accountTransaction);
        return savedAcount;
    }

    @Transactional
    public AccountTransaction credit(String accountId, double amount) {
        if (amount <= 0) throw new NegativeAmountException("Amount must be positive");
        Account account = getAccountById(accountId);

        account.setBalance(account.getBalance() + amount);
        Account savedAccount = accountRepository.save(account);
        accountRepository.save(account);
        AccountTransaction accountTransaction = AccountTransaction.builder()
                .amount(amount)
                .transactionDate(LocalDateTime.now())
                .type(TransactionType.CREDIT)
                .account(savedAccount)
                .build();
        AccountTransaction transaction = accountTransactionRepository.save(accountTransaction);
        return transaction;
    }

    @Transactional
    public AccountTransaction debit(String accountId, double amount) {
        if (amount <= 0) throw new NegativeAmountException("Amount must be positive");
        Account account = getAccountById(accountId);
        if (account.getBalance() < amount) throw new InsufficientBalanceException("Insufficient balance");
        Account savedAccount = accountRepository.save(account);
        accountRepository.save(account);
        AccountTransaction accountTransaction = AccountTransaction.builder()
                .amount(amount)
                .transactionDate(LocalDateTime.now())
                .type(TransactionType.DEBIT)
                .account(savedAccount)
                .build();
        account.setBalance(account.getBalance() - amount);


        AccountTransaction transaction = accountTransactionRepository.save(accountTransaction);
        return transaction;
    }
}
