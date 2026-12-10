package io.github.bahtoureoumartoure.ebank.rest;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountStatus;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.security.AccountSecurityConfig;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(EbankController.class)
@Import(AccountSecurityConfig.class)
class EbankControllerTest {
  @Autowired private MockMvc mockMvc;
  @MockitoBean private EBankService ebankService;
  @MockitoBean private CustomerLookupService customerLookupService;
  @MockitoBean private JwtDecoder jwtDecoder;

  @BeforeEach
  void clearStartupInteractions() {
    clearInvocations(ebankService, customerLookupService);
  }

  @Test
  void returnsAccountDtoInsteadOfJpaEntity() throws Exception {
    when(ebankService.getAccountById("account-1"))
        .thenReturn(
            Account.builder()
                .id("account-1")
                .createdAt(LocalDateTime.parse("2026-01-02T03:04:05"))
                .balance(new BigDecimal("12.50"))
                .type(AccountType.CURRENT_ACCOUNT)
                .status(AccountStatus.CREATED)
                .currency("MAD")
                .customerId(7L)
                .build());
    when(customerLookupService.findCustomerForRead(7L))
        .thenReturn(new AccountCustomerResponse(7L, "Amina", "amina@example.com"));

    mockMvc
        .perform(
            get("/api/accounts/account-1")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value("account-1"))
        .andExpect(jsonPath("$.createdAt").value("2026-01-02T03:04:05"))
        .andExpect(jsonPath("$.balance").value(12.5))
        .andExpect(jsonPath("$.customerId").value(7))
        .andExpect(jsonPath("$.customer.id").value(7))
        .andExpect(jsonPath("$.customer.name").value("Amina"));
  }

  @Test
  void returnsProblemDetailForMissingAccount() throws Exception {
    when(ebankService.getAccountById("missing"))
        .thenThrow(new AccountNotFoundException("Account not found"));

    mockMvc
        .perform(
            get("/api/accounts/missing")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Account not found"))
        .andExpect(jsonPath("$.detail").value("Account not found"))
        .andExpect(jsonPath("$.instance").value("/api/accounts/missing"));
  }

  @Test
  void rejectsInvalidAccountCreationRequest() throws Exception {
    mockMvc
        .perform(
            post("/api/accounts")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "initialBalance": -10,
                      "accountType": "CURRENT_ACCOUNT",
                      "currency": "MAD",
                      "customerId": 7
                    }
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.title").value("Request validation failed"))
        .andExpect(jsonPath("$.errors.initialBalance").exists());

    verifyNoInteractions(ebankService, customerLookupService);
  }

  @Test
  void checksCustomerBeforeCreatingAccount() throws Exception {
    when(customerLookupService.requireCustomer(7L))
        .thenReturn(new AccountCustomerResponse(7L, "Amina", "amina@example.com"));
    when(ebankService.saveNewAccount(
            new BigDecimal("100.00"), AccountType.CURRENT_ACCOUNT, "MAD", 7L))
        .thenReturn(
            Account.builder()
                .id("account-1")
                .balance(new BigDecimal("100.00"))
                .type(AccountType.CURRENT_ACCOUNT)
                .status(AccountStatus.CREATED)
                .currency("MAD")
                .customerId(7L)
                .build());

    mockMvc
        .perform(
            post("/api/accounts")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "initialBalance": 100.00,
                      "accountType": "CURRENT_ACCOUNT",
                      "currency": "MAD",
                      "customerId": 7
                    }
                    """))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/accounts/account-1"))
        .andExpect(jsonPath("$.customer.id").value(7))
        .andExpect(jsonPath("$.customer.name").value("Amina"));

    verify(customerLookupService).requireCustomer(7L);
  }

  @Test
  void rejectsUnauthenticatedRequestsWith401ProblemDetail() throws Exception {
    mockMvc
        .perform(get("/api/accounts"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Authentication required"))
        .andExpect(jsonPath("$.status").value(401));
  }

  @Test
  void forbidsUserRoleOnAccountCreationAndBalanceOperations() throws Exception {
    mockMvc
        .perform(
            post("/api/accounts")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "initialBalance": 100.00,
                      "accountType": "CURRENT_ACCOUNT",
                      "currency": "MAD",
                      "customerId": 7
                    }
                    """))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Access denied"))
        .andExpect(jsonPath("$.status").value(403));

    mockMvc
        .perform(
            post("/api/accounts/account-1/credit")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 25.00}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.title").value("Access denied"));

    mockMvc
        .perform(
            post("/api/accounts/account-1/debit")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\": 25.00}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.title").value("Access denied"));

    verifyNoInteractions(ebankService, customerLookupService);
  }

  @Test
  void hidesOpenApiDocsOutsideDevProfile() throws Exception {
    mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
  }
}
