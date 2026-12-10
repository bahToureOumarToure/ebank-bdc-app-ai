package io.github.bahtoureoumartoure.ebank.rest;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
public class EbankController {
  private final EBankService ebankService;
  private final CustomerLookupService customerLookupService;

  public EbankController(EBankService ebankService, CustomerLookupService customerLookupService) {
    this.ebankService = ebankService;
    this.customerLookupService = customerLookupService;
  }

  @GetMapping("/{accountId}")
  // Autorise la lecture des comptes aux utilisateurs authentifiés (USER ou ADMIN).
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountResponse getAccountById(@PathVariable String accountId) {
    Account account = ebankService.getAccountById(accountId);
    return toResponse(account, customerLookupService.findCustomerForRead(account.getCustomerId()));
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public List<AccountResponse> getAllAccounts() {
    return ebankService.getAllAccounts().stream().map(this::toResponse).toList();
  }

  @PostMapping
  // Réserve la création de compte et les opérations de solde au rôle ADMIN avant l'étape 11b (/me).
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<AccountResponse> saveNewAccount(
      @Valid @RequestBody CreateAccountRequest request) {
    AccountCustomerResponse customer = customerLookupService.requireCustomer(request.customerId());
    Account account =
        ebankService.saveNewAccount(
            request.initialBalance(),
            request.accountType(),
            request.currency(),
            request.customerId());
    AccountResponse accountResponse = toResponse(account, customer);
    return ResponseEntity.created(URI.create("/api/accounts/" + accountResponse.id()))
        .body(accountResponse);
  }

  @PostMapping("/{accountId}/credit")
  @PreAuthorize("hasRole('ADMIN')")
  public AccountTransactionResponse credit(
      @PathVariable String accountId, @Valid @RequestBody AccountOperationRequest request) {
    return AccountDtoMapper.toResponse(ebankService.credit(accountId, request.amount()));
  }

  @PostMapping("/{accountId}/debit")
  @PreAuthorize("hasRole('ADMIN')")
  public AccountTransactionResponse debit(
      @PathVariable String accountId, @Valid @RequestBody AccountOperationRequest request) {
    return AccountDtoMapper.toResponse(ebankService.debit(accountId, request.amount()));
  }

  private AccountResponse toResponse(Account account) {
    return toResponse(account, customerLookupService.findCustomerForRead(account.getCustomerId()));
  }

  private AccountResponse toResponse(Account account, AccountCustomerResponse customer) {
    return AccountDtoMapper.toResponse(account, customer);
  }
}
