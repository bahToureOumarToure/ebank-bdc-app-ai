package io.github.bahtoureoumartoure.ebank.rest;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountDtoMapper;
import io.github.bahtoureoumartoure.ebank.dto.AccountOperationRequest;
import io.github.bahtoureoumartoure.ebank.dto.AccountResponse;
import io.github.bahtoureoumartoure.ebank.dto.AccountTransactionResponse;
import io.github.bahtoureoumartoure.ebank.dto.CreateAccountRequest;
import io.github.bahtoureoumartoure.ebank.dto.OpenMyAccountRequest;
import io.github.bahtoureoumartoure.ebank.dto.TransferRequest;
import io.github.bahtoureoumartoure.ebank.dto.TransferResponse;
import io.github.bahtoureoumartoure.ebank.dto.UpdateAccountStatusRequest;
import io.github.bahtoureoumartoure.ebank.security.CurrentUserIdentity;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import io.github.bahtoureoumartoure.ebank.service.TransferResult;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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

  @GetMapping("/me")
  // Déduit le client uniquement via le JWT propagé vers customer-service (/api/customers/me).
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public List<AccountResponse> getMyAccounts() {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    return ebankService.getAccountsForCustomer(customer.id()).stream()
        .map(account -> toResponse(account, customer))
        .toList();
  }

  @PostMapping("/me")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public ResponseEntity<AccountResponse> openMyAccount(
      @Valid @RequestBody OpenMyAccountRequest request, Authentication authentication) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    String actorId = CurrentUserIdentity.currentUserId(authentication);
    Account account =
        ebankService.requestAccountOpening(
            request.accountType(), request.currency(), customer.id(), actorId);
    AccountResponse response = toResponse(account, customer);
    return ResponseEntity.created(URI.create("/api/accounts/me/" + response.id())).body(response);
  }

  @GetMapping("/me/{accountId}")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountResponse getMyAccountById(@PathVariable String accountId) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    return toResponse(ebankService.getOwnedAccount(accountId, customer.id()), customer);
  }

  @GetMapping("/me/{accountId}/transactions")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public List<AccountTransactionResponse> getMyAccountTransactions(@PathVariable String accountId) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    return ebankService.getOwnedAccountTransactions(accountId, customer.id()).stream()
        .map(AccountDtoMapper::toResponse)
        .toList();
  }

  @PostMapping("/me/{accountId}/credit")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountTransactionResponse creditMyAccount(
      @PathVariable String accountId,
      @Valid @RequestBody AccountOperationRequest request,
      Authentication authentication) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    String actorId = CurrentUserIdentity.currentUserId(authentication);
    return AccountDtoMapper.toResponse(
        ebankService.creditOwnedAccount(accountId, request.amount(), customer.id(), actorId));
  }

  @PostMapping("/me/{accountId}/debit")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountTransactionResponse debitMyAccount(
      @PathVariable String accountId,
      @Valid @RequestBody AccountOperationRequest request,
      Authentication authentication) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    String actorId = CurrentUserIdentity.currentUserId(authentication);
    return AccountDtoMapper.toResponse(
        ebankService.debitOwnedAccount(accountId, request.amount(), customer.id(), actorId));
  }

  @PostMapping("/me/{accountId}/transfer")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public TransferResponse transferFromMyAccount(
      @PathVariable String accountId,
      @Valid @RequestBody TransferRequest request,
      Authentication authentication) {
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    String actorId = CurrentUserIdentity.currentUserId(authentication);
    TransferResult result =
        ebankService.transferOwnedAccount(
            accountId, request.destinationAccountId(), request.amount(), customer.id(), actorId);
    return new TransferResponse(
        AccountDtoMapper.toResponse(result.debitTransaction()),
        AccountDtoMapper.toResponse(result.creditTransaction()));
  }

  @GetMapping("/{accountId}")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AccountResponse getAccountById(
      @PathVariable String accountId, Authentication authentication) {
    if (CurrentUserIdentity.isAdmin(authentication)) {
      Account account = ebankService.getAccountById(accountId);
      return toResponse(
          account, customerLookupService.findCustomerForRead(account.getCustomerId()));
    }
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    return toResponse(ebankService.getOwnedAccount(accountId, customer.id()), customer);
  }

  @GetMapping("/{accountId}/transactions")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public List<AccountTransactionResponse> getAccountTransactions(
      @PathVariable String accountId, Authentication authentication) {
    if (CurrentUserIdentity.isAdmin(authentication)) {
      return ebankService.getAccountTransactions(accountId).stream()
          .map(AccountDtoMapper::toResponse)
          .toList();
    }
    AccountCustomerResponse customer = customerLookupService.requireCurrentCustomer();
    return ebankService.getOwnedAccountTransactions(accountId, customer.id()).stream()
        .map(AccountDtoMapper::toResponse)
        .toList();
  }

  @GetMapping
  // Réserve la liste globale de tous les comptes au rôle ADMIN.
  @PreAuthorize("hasRole('ADMIN')")
  public List<AccountResponse> getAllAccounts() {
    return ebankService.getAllAccounts().stream().map(this::toResponse).toList();
  }

  @PostMapping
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

  @PatchMapping("/{accountId}/status")
  @PreAuthorize("hasRole('ADMIN')")
  public AccountResponse updateAccountStatus(
      @PathVariable String accountId,
      @Valid @RequestBody UpdateAccountStatusRequest request,
      Authentication authentication) {
    String actorId = CurrentUserIdentity.currentUserId(authentication);
    Account updated = ebankService.updateAccountStatus(accountId, request.status(), actorId);
    return toResponse(updated);
  }

  @PostMapping("/{accountId}/credit")
  @PreAuthorize("hasRole('ADMIN')")
  public AccountTransactionResponse credit(
      @PathVariable String accountId,
      @Valid @RequestBody AccountOperationRequest request,
      Authentication authentication) {
    String actorId = CurrentUserIdentity.currentUserId(authentication);
    return AccountDtoMapper.toResponse(ebankService.credit(accountId, request.amount(), actorId));
  }

  @PostMapping("/{accountId}/debit")
  @PreAuthorize("hasRole('ADMIN')")
  public AccountTransactionResponse debit(
      @PathVariable String accountId,
      @Valid @RequestBody AccountOperationRequest request,
      Authentication authentication) {
    String actorId = CurrentUserIdentity.currentUserId(authentication);
    return AccountDtoMapper.toResponse(ebankService.debit(accountId, request.amount(), actorId));
  }

  private AccountResponse toResponse(Account account) {
    return toResponse(account, customerLookupService.findCustomerForRead(account.getCustomerId()));
  }

  private AccountResponse toResponse(Account account, AccountCustomerResponse customer) {
    return AccountDtoMapper.toResponse(account, customer);
  }
}
