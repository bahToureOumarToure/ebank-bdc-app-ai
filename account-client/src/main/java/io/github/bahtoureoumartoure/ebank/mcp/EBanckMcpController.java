package io.github.bahtoureoumartoure.ebank.mcp;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountDtoMapper;
import io.github.bahtoureoumartoure.ebank.dto.AccountResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountTransactionResponse;
import io.github.bahtoureoumartoure.ebank.dto.TransferResponse;
import io.github.bahtoureoumartoure.ebank.security.CurrentUserIdentity;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import io.github.bahtoureoumartoure.ebank.service.TransferResult;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class EBanckMcpController {
  private final EBankService ebankService;
  private final CustomerLookupService customerLookupService;

  public EBanckMcpController(
      EBankService ebankService, CustomerLookupService customerLookupService) {
    this.ebankService = ebankService;
    this.customerLookupService = customerLookupService;
  }

  @McpTool(
      title = "Get my accounts",
      description = "Returns the authenticated user's own accounts without changing data.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  // L'identité est dérivée côté serveur via le JWT relayé : le LLM ne choisit jamais customerId.
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public List<AccountResponse> getMyAccounts() {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    return ebankService.getAccountsForCustomer(customer.id()).stream()
        .map(account -> toResponse(account, customer))
        .toList();
  }

  @McpTool(
      title = "Get my account by ID",
      description = "Returns one of the authenticated user's accounts without changing data.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountResponse getMyAccountById(
      @McpArg(
              name = "accountId",
              description = "The owned account ID to retrieve.",
              required = true)
          String accountId) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    return toResponse(ebankService.getOwnedAccount(accountId, customer.id()), customer);
  }

  @McpTool(
      title = "Get my account transactions",
      description = "Returns transactions of one of the authenticated user's accounts.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public List<AccountTransactionResponse> getMyAccountTransactions(
      @McpArg(
              name = "accountId",
              description = "The owned account ID whose transactions are requested.",
              required = true)
          String accountId) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    return ebankService.getOwnedAccountTransactions(accountId, customer.id()).stream()
        .map(AccountDtoMapper::toResponse)
        .toList();
  }

  @McpTool(
      title = "Open my account",
      description = "Opens a new PENDING bank account for the authenticated user.")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountResponse openMyAccount(
      @McpArg(
              name = "accountType",
              description = "The account type (CURRENT_ACCOUNT or SAVING_ACCOUNT).",
              required = true)
          AccountType accountType,
      @McpArg(name = "currency", description = "The 3-letter currency code.", required = true)
          String currency) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    String actorId =
        CurrentUserIdentity.currentUserId(SecurityContextHolder.getContext().getAuthentication());
    Account account =
        ebankService.requestAccountOpening(accountType, currency, customer.id(), actorId);
    return toResponse(account, customer);
  }

  @McpTool(
      title = "Credit my account",
      description = "Adds a positive amount to an ACTIVATED account owned by the user.")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountTransactionResponse creditMyAccount(
      @McpArg(name = "accountId", description = "The owned account ID to credit.", required = true)
          String accountId,
      @McpArg(name = "amount", description = "The positive amount to add.", required = true)
          BigDecimal amount) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    String actorId =
        CurrentUserIdentity.currentUserId(SecurityContextHolder.getContext().getAuthentication());
    return AccountDtoMapper.toResponse(
        ebankService.creditOwnedAccount(accountId, amount, customer.id(), actorId));
  }

  @McpTool(
      title = "Debit my account",
      description = "Subtracts a positive amount from an ACTIVATED account owned by the user.")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountTransactionResponse debitMyAccount(
      @McpArg(name = "accountId", description = "The owned account ID to debit.", required = true)
          String accountId,
      @McpArg(name = "amount", description = "The positive amount to subtract.", required = true)
          BigDecimal amount) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    String actorId =
        CurrentUserIdentity.currentUserId(SecurityContextHolder.getContext().getAuthentication());
    return AccountDtoMapper.toResponse(
        ebankService.debitOwnedAccount(accountId, amount, customer.id(), actorId));
  }

  @McpTool(
      title = "Transfer from my account",
      description = "Transfers a positive amount from an owned ACTIVATED account to another.")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public TransferResponse transferFromMyAccount(
      @McpArg(
              name = "sourceAccountId",
              description = "The owned source account ID.",
              required = true)
          String sourceAccountId,
      @McpArg(
              name = "destinationAccountId",
              description = "The destination account ID.",
              required = true)
          String destinationAccountId,
      @McpArg(name = "amount", description = "The positive amount to transfer.", required = true)
          BigDecimal amount) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    String actorId =
        CurrentUserIdentity.currentUserId(SecurityContextHolder.getContext().getAuthentication());
    TransferResult result =
        ebankService.transferOwnedAccount(
            sourceAccountId, destinationAccountId, amount, customer.id(), actorId);
    return new TransferResponse(
        AccountDtoMapper.toResponse(result.debitTransaction()),
        AccountDtoMapper.toResponse(result.creditTransaction()));
  }

  @McpTool(
      title = "Get account by ID",
      description = "Returns an account and its customer details without changing account data.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  // Réserve les tools globaux MCP à l'ADMIN ; les utilisateurs passent par les tools *My*.
  @PreAuthorize("hasRole('ADMIN')")
  public AccountResponse getAccountById(
      @McpArg(name = "accountId", description = "The account ID to retrieve.", required = true)
          String accountId) {
    Account account = ebankService.getAccountById(accountId);
    return toResponse(account, customerLookupService.findCustomerForRead(account.getCustomerId()));
  }

  @McpTool(
      title = "List accounts",
      description = "Returns all accounts with their customer details.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  @PreAuthorize("hasRole('ADMIN')")
  public List<AccountResponse> getAllAccounts() {
    return ebankService.getAllAccounts().stream().map(this::toResponse).toList();
  }

  @McpTool(title = "Create account", description = "Creates an account for an existing customer.")
  @PreAuthorize("hasRole('ADMIN')")
  public AccountResponse saveNewAccount(
      @McpArg(
              name = "initialBalance",
              description = "The non-negative opening balance.",
              required = true)
          BigDecimal initialBalance,
      @McpArg(name = "accountType", description = "The account type.", required = true)
          AccountType accountType,
      @McpArg(name = "currency", description = "The account currency code.", required = true)
          String currency,
      @McpArg(name = "customerId", description = "The existing customer's ID.", required = true)
          Long customerId) {
    AccountCustomerResponse customer = customerLookupService.requireCustomer(customerId);
    Account account =
        ebankService.saveNewAccount(initialBalance, accountType, currency, customerId);
    return toResponse(account, customer);
  }

  @McpTool(
      title = "Credit account",
      description = "Adds a positive amount to an account and returns the transaction.")
  @PreAuthorize("hasRole('ADMIN')")
  public AccountTransactionResponse credit(
      @McpArg(name = "accountId", description = "The account ID to credit.", required = true)
          String accountId,
      @McpArg(name = "amount", description = "The positive amount to add.", required = true)
          BigDecimal amount) {
    String actorId =
        CurrentUserIdentity.currentUserId(SecurityContextHolder.getContext().getAuthentication());
    return AccountDtoMapper.toResponse(ebankService.credit(accountId, amount, actorId));
  }

  @McpTool(
      title = "Debit account",
      description = "Subtracts a positive amount from an account and returns the transaction.")
  @PreAuthorize("hasRole('ADMIN')")
  public AccountTransactionResponse debit(
      @McpArg(name = "accountId", description = "The account ID to debit.", required = true)
          String accountId,
      @McpArg(name = "amount", description = "The positive amount to subtract.", required = true)
          BigDecimal amount) {
    String actorId =
        CurrentUserIdentity.currentUserId(SecurityContextHolder.getContext().getAuthentication());
    return AccountDtoMapper.toResponse(ebankService.debit(accountId, amount, actorId));
  }

  private AccountResponse toResponse(Account account) {
    return toResponse(account, customerLookupService.findCustomerForRead(account.getCustomerId()));
  }

  private AccountResponse toResponse(Account account, AccountCustomerResponse customer) {
    return AccountDtoMapper.toResponse(account, customer);
  }
}
