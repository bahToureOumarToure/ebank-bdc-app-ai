package io.github.bahtoureoumartoure.ebank.customerservice.graphql;

import static org.mockito.Mockito.when;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@GraphQlTest(CustomerGraphQLController.class)
class CustomerGraphQLControllerTest {
  @Autowired private GraphQlTester graphQlTester;
  @MockitoBean private CustomerService customerService;
  @MockitoBean private CustomerRepository customerRepository;

  @Test
  void returnsCustomerResponseForQuery() {
    when(customerService.getCustomerById(1L))
        .thenReturn(Customer.builder().id(1L).name("Amina").email("amina@example.com").build());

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
}
