package io.github.bahtoureoumartoure.ebank.customerservice.graphql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import io.github.bahtoureoumartoure.ebank.customerservice.security.CustomerSecurityConfig;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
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

@GraphQlTest(CustomerGraphQLController.class)
@Import(CustomerSecurityConfig.class)
class CustomerGraphQLControllerTest {
  @Autowired private GraphQlTester graphQlTester;
  @MockitoBean private CustomerService customerService;
  @MockitoBean private CustomerRepository customerRepository;
  @MockitoBean private JwtDecoder jwtDecoder;

  @Test
  @WithMockUser(username = "sub-1", roles = "USER")
  void returnsCustomerResponseForOwnedQuery() {
    when(customerService.getCustomerForActor(1L, "sub-1", false))
        .thenReturn(
            Customer.builder()
                .id(1L)
                .userId("sub-1")
                .name("Amina")
                .email("amina@example.com")
                .build());

    var response =
        graphQlTester
            .document(
                """
                query {
                  getCustomerById(id: "1") {
                    id
                    name
                    email
                  }
                }
                """)
            .execute();

    response.errors().verify();
    response.path("getCustomerById.id").entity(String.class).isEqualTo("1");
    response.path("getCustomerById.name").entity(String.class).isEqualTo("Amina");
    response.path("getCustomerById.email").entity(String.class).isEqualTo("amina@example.com");
  }

  @Test
  @WithMockUser(username = "sub-1", roles = "USER")
  void forbidsCustomerQueryForOtherCustomerOrGlobalList() {
    when(customerService.getCustomerForActor(2L, "sub-1", false))
        .thenThrow(new AccessDeniedException("You do not have access to this customer"));

    graphQlTester
        .document("query { getCustomerById(id: \"2\") { id } }")
        .execute()
        .errors()
        .satisfy(errors -> assertEquals(ErrorType.FORBIDDEN, errors.get(0).getErrorType()));

    graphQlTester
        .document("query { getAllCustomers { id } }")
        .execute()
        .errors()
        .satisfy(errors -> assertEquals(ErrorType.FORBIDDEN, errors.get(0).getErrorType()));
  }

  @Test
  @WithMockUser(roles = "USER")
  void forbidsSaveCustomerMutationForUserRole() {
    var response =
        graphQlTester
            .document(
                """
                mutation {
                  saveCustomer(customer: { name: "Amina", email: "amina@example.com" }) {
                    id
                  }
                }
                """)
            .execute();

    response
        .errors()
        .satisfy(errors -> assertEquals(ErrorType.FORBIDDEN, errors.get(0).getErrorType()));
    verifyNoInteractions(customerService);
  }

  @Test
  @WithMockUser(roles = "ADMIN")
  void allowsSaveCustomerMutationForAdminRole() {
    CreateCustomerRequest request = new CreateCustomerRequest("Amina", "amina@example.com");
    when(customerService.createCustomer(request))
        .thenReturn(Customer.builder().id(3L).name("Amina").email("amina@example.com").build());

    var response =
        graphQlTester
            .document(
                """
                mutation {
                  saveCustomer(customer: { name: "Amina", email: "amina@example.com" }) {
                    id
                    name
                    email
                  }
                }
                """)
            .execute();

    response.errors().verify();
    response.path("saveCustomer.id").entity(String.class).isEqualTo("3");
    response.path("saveCustomer.name").entity(String.class).isEqualTo("Amina");
  }
}
