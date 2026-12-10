package io.github.bahtoureoumartoure.ebank.security;

import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.bahtoureoumartoure.ebank.client.CustomerLookupService;
import io.github.bahtoureoumartoure.ebank.rest.EbankController;
import io.github.bahtoureoumartoure.ebank.service.EBankService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(EbankController.class)
@Import(AccountSecurityConfig.class)
// Active le profil dev pour vérifier que les endpoints d'inspection sont permis sans jeton en dev
// uniquement.
@ActiveProfiles({"test", "dev"})
class AccountSecurityDevProfileTest {
  @Autowired private MockMvc mockMvc;
  @MockitoBean private EBankService ebankService;
  @MockitoBean private CustomerLookupService customerLookupService;
  @MockitoBean private JwtDecoder jwtDecoder;

  @Test
  void permitsInspectionRoutesInDevWhileProtectingApiEndpoints() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().is(not(401)))
        .andExpect(status().is(not(403)));
    mockMvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
  }
}
