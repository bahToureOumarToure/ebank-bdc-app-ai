package io.github.bahtoureoumartoure.ebank.customerservice.rest;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import io.github.bahtoureoumartoure.ebank.customerservice.domain.Customer;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.CreateCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.dto.OnboardCustomerRequest;
import io.github.bahtoureoumartoure.ebank.customerservice.exception.CustomerNotFoundException;
import io.github.bahtoureoumartoure.ebank.customerservice.repository.CustomerRepository;
import io.github.bahtoureoumartoure.ebank.customerservice.security.CustomerSecurityConfig;
import io.github.bahtoureoumartoure.ebank.customerservice.service.CustomerService;
import io.github.bahtoureoumartoure.ebank.customerservice.service.OnboardingResult;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CustomerRestController.class)
@Import(CustomerSecurityConfig.class)
class CustomerRestControllerTest {
  @Autowired private MockMvc mockMvc;
  @MockitoBean private CustomerService customerService;
  @MockitoBean private CustomerRepository customerRepository;
  @MockitoBean private JwtDecoder jwtDecoder;

  @Test
  void returnsCustomerDtoForOwnerAndForbidsOtherUserWith403() throws Exception {
    when(customerService.getCustomerForActor(1L, "sub-1", false))
        .thenReturn(
            Customer.builder()
                .id(1L)
                .userId("sub-1")
                .name("Amina")
                .email("amina@example.com")
                .build());
    when(customerService.getCustomerForActor(2L, "sub-1", false))
        .thenThrow(new AccessDeniedException("You do not have access to this customer"));

    mockMvc
        .perform(
            get("/api/customers/1")
                .with(
                    jwt()
                        .jwt(j -> j.subject("sub-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.userId").value("sub-1"))
        .andExpect(jsonPath("$.name").value("Amina"))
        .andExpect(jsonPath("$.email").value("amina@example.com"))
        .andExpect(jsonPath("$.customer").doesNotExist());

    mockMvc
        .perform(
            get("/api/customers/2")
                .with(
                    jwt()
                        .jwt(j -> j.subject("sub-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Access denied"))
        .andExpect(jsonPath("$.status").value(403));
  }

  @Test
  void restrictsGlobalCustomerListingToAdminRole() throws Exception {
    when(customerService.getAllCustomers())
        .thenReturn(
            List.of(Customer.builder().id(1L).name("Amina").email("amina@example.com").build()));

    mockMvc
        .perform(
            get("/api/customers").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.status").value(403));

    mockMvc
        .perform(
            get("/api/customers").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(1));
  }

  @Test
  void onboardsAndReturnsAuthenticatedCustomerProfile() throws Exception {
    OnboardCustomerRequest request =
        new OnboardCustomerRequest("Amina", "amina@example.com", "+212600000001");
    Customer onboarded =
        Customer.builder()
            .id(12L)
            .userId("sub-12")
            .name("Amina")
            .email("amina@example.com")
            .phone("+212600000001")
            .build();
    when(customerService.onboardCustomer("sub-12", request))
        .thenReturn(new OnboardingResult(onboarded, true))
        .thenReturn(new OnboardingResult(onboarded, false));
    when(customerService.getCustomerByUserId("sub-12")).thenReturn(onboarded);

    mockMvc
        .perform(
            post("/api/customers/me")
                .with(
                    jwt()
                        .jwt(j -> j.subject("sub-12"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"Amina\",\"email\":\"amina@example.com\",\"phone\":\"+212600000001\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/customers/me"))
        .andExpect(jsonPath("$.id").value(12))
        .andExpect(jsonPath("$.userId").value("sub-12"));

    mockMvc
        .perform(
            post("/api/customers/me")
                .with(
                    jwt()
                        .jwt(j -> j.subject("sub-12"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"Amina\",\"email\":\"amina@example.com\",\"phone\":\"+212600000001\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(12));

    mockMvc
        .perform(
            get("/api/customers/me")
                .with(
                    jwt()
                        .jwt(j -> j.subject("sub-12"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("amina@example.com"));
  }

  @Test
  void returnsProblemDetailForMissingCustomer() throws Exception {
    when(customerService.getCustomerForActor(7L, "admin-sub", true))
        .thenThrow(new CustomerNotFoundException());

    mockMvc
        .perform(
            get("/api/customers/7")
                .with(
                    jwt()
                        .jwt(j -> j.subject("admin-sub"))
                        .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
        .andExpect(status().isNotFound())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Customer not found"))
        .andExpect(jsonPath("$.instance").value("/api/customers/7"));
  }

  @Test
  void rejectsInvalidCustomerRequest() throws Exception {
    mockMvc
        .perform(
            post("/api/customers")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\", \"email\":\"invalid\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.title").value("Request validation failed"))
        .andExpect(jsonPath("$.errors.name").exists())
        .andExpect(jsonPath("$.errors.email").exists());

    verifyNoInteractions(customerService);
  }

  @Test
  void rejectsUnauthenticatedRequestsWith401ProblemDetail() throws Exception {
    mockMvc
        .perform(get("/api/customers"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Authentication required"))
        .andExpect(jsonPath("$.status").value(401));
  }

  @Test
  void forbidsUserRoleOnCustomerCreation() throws Exception {
    mockMvc
        .perform(
            post("/api/customers")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Amina\", \"email\":\"amina@example.com\"}"))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Access denied"))
        .andExpect(jsonPath("$.status").value(403));

    verifyNoInteractions(customerService);
  }

  @Test
  void allowsAdminRoleToCreateCustomer() throws Exception {
    CreateCustomerRequest request = new CreateCustomerRequest("Amina", "amina@example.com");
    when(customerService.createCustomer(request))
        .thenReturn(Customer.builder().id(9L).name("Amina").email("amina@example.com").build());

    mockMvc
        .perform(
            post("/api/customers")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Amina\", \"email\":\"amina@example.com\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/customers/9"))
        .andExpect(jsonPath("$.id").value(9));
  }
}
