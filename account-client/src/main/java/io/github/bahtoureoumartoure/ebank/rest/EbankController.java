package io.github.bahtoureoumartoure.ebank.rest;

import io.github.bahtoureoumartoure.ebank.dto.AccountDtoMapper;
import io.github.bahtoureoumartoure.ebank.dto.AccountOperationRequest;
import io.github.bahtoureoumartoure.ebank.dto.AccountResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountTransactionResponse;
import io.github.bahtoureoumartoure.ebank.dto.CreateAccountRequest;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EbankController {
  private final EBankService ebankService;

  public EbankController(EBankService ebankService) {
    this.ebankService = ebankService;
  }

  @GetMapping("/accounts/{accountId}")
  public AccountResponse getAccountById(@PathVariable String accountId) {
    return AccountDtoMapper.toResponse(ebankService.getAccountById(accountId));
  }

  @GetMapping("/accounts")
  public List<AccountResponse> getAllAccounts() {
    return ebankService.getAllAccounts().stream().map(AccountDtoMapper::toResponse).toList();
  }

  @PostMapping("/accounts")
  public ResponseEntity<AccountResponse> saveNewAccount(
      @Valid @RequestBody CreateAccountRequest request) {
    AccountResponse account =
        AccountDtoMapper.toResponse(
            ebankService.saveNewAccount(
                request.initialBalance(),
                request.accountType(),
                request.currency(),
                request.customerId()));
    return ResponseEntity.created(URI.create("/accounts/" + account.id())).body(account);
  }

  @PostMapping("/accounts/{accountId}/credit")
  public AccountTransactionResponse credit(
      @PathVariable String accountId, @Valid @RequestBody AccountOperationRequest request) {
    return AccountDtoMapper.toResponse(ebankService.credit(accountId, request.amount()));
  }

  @PostMapping("/accounts/{accountId}/debit")
  public AccountTransactionResponse debit(
      @PathVariable String accountId, @Valid @RequestBody AccountOperationRequest request) {
    return AccountDtoMapper.toResponse(ebankService.debit(accountId, request.amount()));
  }
}
