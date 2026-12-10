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

  public static AccountGraphQLResponse toGraphQLResponse(
      Account account, AccountCustomerResponse customer) {
    return new AccountGraphQLResponse(
        account.getId(),
        account.getCreatedAt().toString(),
        account.getBalance().toPlainString(),
        account.getType(),
        account.getStatus(),
        account.getCurrency(),
        account.getCustomerId(),
        customer);
  }

  public static AccountTransactionGraphQLResponse toGraphQLResponse(
      AccountTransaction transaction) {
    // Les chaînes préservent les décimales et évitent des scalaires GraphQL personnalisés.
    return new AccountTransactionGraphQLResponse(
        transaction.getId(),
        transaction.getTransactionDate().toString(),
        transaction.getAmount().toPlainString(),
        transaction.getType(),
        transaction.getAccount().getId(),
        transaction.getCustomerId());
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
