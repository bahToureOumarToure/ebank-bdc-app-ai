package io.github.bahtoureoumartoure.ebank.dto;

import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;

public final class AccountDtoMapper {
  private AccountDtoMapper() {}

  public static AccountResponse toResponse(Account account, AccountCustomerResponse customer) {
    return new AccountResponse(
        account.getId(),
        account.getCreatedAt(),
        account.getBalance(),
        account.getType(),
        account.getStatus(),
        account.getCurrency(),
        account.getCustomerId(),
        customer);
  }

  public static AccountTransactionResponse toResponse(AccountTransaction transaction) {
    return new AccountTransactionResponse(
        transaction.getId(),
        transaction.getTransactionDate(),
        transaction.getAmount(),
        transaction.getType(),
        transaction.getAccount().getId(),
        transaction.getCustomerId());
  }
}
