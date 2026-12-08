package io.github.bahtoureoumartoure.ebank.mcp;

import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import jakarta.transaction.Transactional;
import org.springframework.ai.mcp.annotation.McpArg;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

import java.util.List;


@Component
public class EBanckMcpController {
    private final EBankService ebankService;

    public EBanckMcpController(EBankService ebankService) {
        this.ebankService = ebankService;

    }

    @McpTool(description = "Get account by id")
    public Account getAccountById(@McpArg(description = "the accont id") String accountId) throws AccountNotFoundException {
        return ebankService.getAccountById(accountId);
    }

    @McpTool(description = "Get all accounts")
    public List<Account> getAllAccounts() {
        return ebankService.getAllAccounts();
    }


    @McpTool(description = "Save new account")
    public Account saveNewAccount(@McpArg(description = "The initial balance") double initialeBalance, @McpArg(description = "The account type") AccountType accountType, @McpArg(description = "The currency") String courrency, @McpArg(description = "The owner customer id")  Long customerId) {
        return ebankService.saveNewAccount(initialeBalance, accountType, courrency, customerId);
    }

    @McpTool(description = "Credit Account")
    public AccountTransaction credit(@McpArg(description = "The account id") String accountId, @McpArg(description = "The crdited amount") double amount) {
        return ebankService.credit(accountId, amount);
    }

    @McpTool(description = "Debit Account")
    public AccountTransaction debit(@McpArg(description = "The account id") String accountId, @McpArg(description = "The debited amount ") double amount) {
        return ebankService.debit(accountId, amount);
    }

}
