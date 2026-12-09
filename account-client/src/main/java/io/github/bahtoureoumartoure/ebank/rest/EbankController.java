package io.github.bahtoureoumartoure.ebank.rest;

import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class EbankController {
    private EBankService ebankService;

    public EbankController(EBankService ebankService) {
        this.ebankService = ebankService;
    }

    @GetMapping("/accounts/{accountId}")
    public Account getAccountById(@PathVariable String accountId) throws AccountNotFoundException {
        return ebankService.getAccountById(accountId);
    }

    @GetMapping("/accounts")

    public List<Account> getAllAccounts() {
        return ebankService.getAllAccounts();
    }

    @PostMapping("/accounts/save")
    public Account saveNewAccount(double initialeBalance, AccountType accountType, String courrency, Long customerId) {
        return ebankService.saveNewAccount(initialeBalance, accountType, courrency, customerId);
    }

    @PostMapping("/accounts/credit")
    public AccountTransaction credit(String accountId, double amount) {
        return ebankService.credit(accountId, amount);
    }

    @PostMapping("/accounts/debit")
    public AccountTransaction debit(String accountId, double amount) {
        return ebankService.debit(accountId, amount);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity Excetionhandler(Exception ex) {
        return ResponseEntity.internalServerError().body(Map.of("ErrorMessage", ex.getMessage()));
    }
}
