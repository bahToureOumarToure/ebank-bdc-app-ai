package io.github.bahtoureoumartoure.ebank.mcp;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountDtoMapper;
import io.github.bahtoureoumartoure.ebank.dto.AccountResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountTransactionResponse;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.security.access.prepost.PreAuthorize;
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
      title = "Get account by ID",
      description = "Returns an account and its customer details without changing account data.",
      annotations = @McpTool.McpAnnotations(readOnlyHint = true))
  // Autorise les lectures MCP aux rôles USER et ADMIN.
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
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
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public List<AccountResponse> getAllAccounts() {
    return ebankService.getAllAccounts().stream().map(this::toResponse).toList();
  }

  @McpTool(title = "Create account", description = "Creates an account for an existing customer.")
  // Réserve les tools MCP d'écriture au rôle ADMIN avant l'étape 11b (/me).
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
    return AccountDtoMapper.toResponse(ebankService.credit(accountId, amount));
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
    return AccountDtoMapper.toResponse(ebankService.debit(accountId, amount));
  }

  private AccountResponse toResponse(Account account) {
    return toResponse(account, customerLookupService.findCustomerForRead(account.getCustomerId()));
  }

  private AccountResponse toResponse(Account account, AccountCustomerResponse customer) {
    return AccountDtoMapper.toResponse(account, customer);
  }
}
