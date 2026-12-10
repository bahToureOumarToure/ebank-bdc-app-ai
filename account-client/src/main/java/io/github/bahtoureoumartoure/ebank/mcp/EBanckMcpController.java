package io.github.bahtoureoumartoure.ebank.mcp;

import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.dto.AccountDtoMapper;
import io.github.bahtoureoumartoure.ebank.dto.AccountResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountTransactionResponse;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

@Component
public class EBanckMcpController {
  private final EBankService ebankService;

  public EBanckMcpController(EBankService ebankService) {
    this.ebankService = ebankService;
  }

  @McpTool(description = "Get account by id")
  public AccountResponse getAccountById(@McpArg(description = "The account id") String accountId) {
    return AccountDtoMapper.toResponse(ebankService.getAccountById(accountId));
  }

  @McpTool(description = "Get all accounts")
  public List<AccountResponse> getAllAccounts() {
    return ebankService.getAllAccounts().stream().map(AccountDtoMapper::toResponse).toList();
  }

  @McpTool(description = "Save new account")
  public AccountResponse saveNewAccount(
      @McpArg(description = "The initial balance") BigDecimal initialBalance,
      @McpArg(description = "The account type") AccountType accountType,
      @McpArg(description = "The currency") String currency,
      @McpArg(description = "The owner customer id") Long customerId) {
    return AccountDtoMapper.toResponse(
        ebankService.saveNewAccount(initialBalance, accountType, currency, customerId));
  }

  @McpTool(description = "Credit Account")
  public AccountTransactionResponse credit(
      @McpArg(description = "The account id") String accountId,
      @McpArg(description = "The credited amount") BigDecimal amount) {
    return AccountDtoMapper.toResponse(ebankService.credit(accountId, amount));
  }

  @McpTool(description = "Debit Account")
  public AccountTransactionResponse debit(
      @McpArg(description = "The account id") String accountId,
      @McpArg(description = "The debited amount") BigDecimal amount) {
    return AccountDtoMapper.toResponse(ebankService.debit(accountId, amount));
  }
}
