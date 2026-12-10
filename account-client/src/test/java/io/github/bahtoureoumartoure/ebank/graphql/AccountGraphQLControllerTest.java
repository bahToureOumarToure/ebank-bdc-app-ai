package io.github.bahtoureoumartoure.ebank.graphql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.domain.Account;
import io.github.bahtoureoumartoure.ebank.domain.AccountStatus;
import io.github.bahtoureoumartoure.ebank.domain.AccountTransaction;
import io.github.bahtoureoumartoure.ebank.domain.AccountType;
import io.github.bahtoureoumartoure.ebank.domain.TransactionType;
import io.github.bahtoureoumartoure.ebank.dto.AccountCustomerResponse;
import io.github.bahtoureoumartoure.ebank.exception.AccountNotFoundException;
import io.github.bahtoureoumartoure.ebank.security.AccountSecurityConfig;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@GraphQlTest(AccountGraphQLController.class)
@Import(AccountSecurityConfig.class)
class AccountGraphQLControllerTest {
  @Autowired private GraphQlTester graphQlTester;
  @MockitoBean private EBankService ebankService;
  @MockitoBean private CustomerLookupService customerLookupService;
  @MockitoBean private JwtDecoder jwtDecoder;

  @BeforeEach
  void clearStartupInteractions() {
    clearInvocations(ebankService, customerLookupService);
  }

  @Test
  @WithMockUser(roles = "USER")
  void returnsCustomerEnrichedAccountWithExactMoneyValues() {
    when(customerLookupService.requireCurrentCustomer())
        .thenReturn(new AccountCustomerResponse(7L, "Amina", "amina@example.com"));
    when(ebankService.getOwnedAccount("account-1", 7L))
        .thenReturn(
            Account.builder()
                .id("account-1")
                .createdAt(LocalDateTime.parse("2026-01-02T03:04:05"))
                .balance(new BigDecimal("12.5000"))
                .type(AccountType.CURRENT_ACCOUNT)
                .status(AccountStatus.ACTIVATED)
                .currency("MAD")
                .customerId(7L)
                .build());

    var response =
        graphQlTester
            .document(
                """
                query {
                  getAccountById(id: "account-1") {
                    id
                    createdAt
                    balance
                    customer { id name email }
                  }
                }
                """)
            .execute();
    response.path("getAccountById.id").entity(String.class).isEqualTo("account-1");
    response.path("getAccountById.createdAt").entity(String.class).isEqualTo("2026-01-02T03:04:05");
    response.path("getAccountById.balance").entity(String.class).isEqualTo("12.5000");
    response.path("getAccountById.customer.name").entity(String.class).isEqualTo("Amina");
  }

  @Test
  @WithMockUser(roles = "USER")
  void forbidsUserRoleFromAccessingForeignAccountOrAllAccounts() {
    when(customerLookupService.requireCurrentCustomer())
        .thenReturn(new AccountCustomerResponse(7L, "Amina", "amina@example.com"));
    when(ebankService.getOwnedAccount("foreign-account", 7L))
        .thenThrow(
            new AccessDeniedException("Account does not belong to the authenticated customer"));

    graphQlTester
        .document("query { getAccountById(id: \"foreign-account\") { id } }")
        .execute()
        .errors()
        .satisfy(errors -> assertEquals(ErrorType.FORBIDDEN, errors.get(0).getErrorType()));

    graphQlTester
        .document("query { getAllAccounts { id } }")
        .execute()
        .errors()
        .satisfy(errors -> assertEquals(ErrorType.FORBIDDEN, errors.get(0).getErrorType()));
  }

  @Test
  @WithMockUser(roles = "ADMIN")
  void returnsAllAccountsAsGraphQLDtos() {
    when(ebankService.getAllAccounts())
        .thenReturn(
            List.of(
                Account.builder()
                    .id("account-1")
                    .createdAt(LocalDateTime.parse("2026-01-02T03:04:05"))
                    .balance(new BigDecimal("12.5000"))
                    .type(AccountType.CURRENT_ACCOUNT)
                    .status(AccountStatus.ACTIVATED)
                    .currency("MAD")
                    .customerId(7L)
                    .build()));
    when(customerLookupService.findCustomerForRead(7L))
        .thenReturn(new AccountCustomerResponse(7L, "Amina", "amina@example.com"));

    var response =
        graphQlTester.document("query { getAllAccounts { id customer { name } } }").execute();

    response.errors().verify();
    response.path("getAllAccounts[0].id").entity(String.class).isEqualTo("account-1");
    response.path("getAllAccounts[0].customer.name").entity(String.class).isEqualTo("Amina");
  }

  @Test
  @WithMockUser(roles = "ADMIN")
  void creditMutationPreservesDecimalScale() {
    when(ebankService.credit("account-1", new BigDecimal("10.2500")))
        .thenReturn(
            AccountTransaction.builder()
                .id(21L)
                .transactionDate(LocalDateTime.parse("2026-01-02T03:04:05"))
                .amount(new BigDecimal("10.2500"))
                .type(TransactionType.CREDIT)
                .account(Account.builder().id("account-1").build())
                .customerId(7L)
                .build());

    var response =
        graphQlTester
            .document(
                """
                mutation {
                  credit(accountId: "account-1", amount: "10.2500") {
                    id
                    amount
                    type
                    accountId
                  }
                }
                """)
            .execute();

    response.errors().verify();
    response.path("credit.id").entity(String.class).isEqualTo("21");
    response.path("credit.amount").entity(String.class).isEqualTo("10.2500");
    response.path("credit.type").entity(String.class).isEqualTo("CREDIT");
    response.path("credit.accountId").entity(String.class).isEqualTo("account-1");
    verify(ebankService).credit("account-1", new BigDecimal("10.2500"));
  }

  @Test
  @WithMockUser(roles = "ADMIN")
  void debitMutationPreservesDecimalScale() {
    when(ebankService.debit("account-1", new BigDecimal("0.0100")))
        .thenReturn(
            AccountTransaction.builder()
                .id(22L)
                .transactionDate(LocalDateTime.parse("2026-01-02T03:04:05"))
                .amount(new BigDecimal("0.0100"))
                .type(TransactionType.DEBIT)
                .account(Account.builder().id("account-1").build())
                .customerId(7L)
                .build());

    var response =
        graphQlTester
            .document(
                """
                mutation {
                  debit(accountId: "account-1", amount: "0.0100") {
                    amount
                    type
                  }
                }
                """)
            .execute();

    response.errors().verify();
    response.path("debit.amount").entity(String.class).isEqualTo("0.0100");
    response.path("debit.type").entity(String.class).isEqualTo("DEBIT");
    verify(ebankService).debit("account-1", new BigDecimal("0.0100"));
  }

  @Test
  @WithMockUser(roles = "ADMIN")
  void rejectsNonDecimalMutationAmounts() {
    var response =
        graphQlTester
            .document("mutation { credit(accountId: \"account-1\", amount: \"ten\") { id } }")
            .execute();

    response
        .errors()
        .satisfy(errors -> assertEquals(ErrorType.BAD_REQUEST, errors.get(0).getErrorType()));
    verifyNoInteractions(ebankService);
  }

  @Test
  @WithMockUser(roles = "USER")
  void mapsMissingAccountToNotFoundGraphQLError() {
    when(customerLookupService.requireCurrentCustomer())
        .thenReturn(new AccountCustomerResponse(7L, "Amina", "amina@example.com"));
    when(ebankService.getOwnedAccount("missing", 7L))
        .thenThrow(new AccountNotFoundException("Account not found"));

    var response =
        graphQlTester.document("query { getAccountById(id: \"missing\") { id } }").execute();

    response
        .errors()
        .satisfy(errors -> assertEquals(ErrorType.NOT_FOUND, errors.get(0).getErrorType()));
  }

  @Test
  @WithMockUser(roles = "USER")
  void forbidsCreditMutationForUserRole() {
    var response =
        graphQlTester
            .document("mutation { credit(accountId: \"account-1\", amount: \"10.00\") { id } }")
            .execute();

    response
        .errors()
        .satisfy(errors -> assertEquals(ErrorType.FORBIDDEN, errors.get(0).getErrorType()));
    verifyNoInteractions(ebankService);
  }
}
