package io.github.bahtoureoumartoure.ebank.ebankaiagent.rest;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.AgentChatResponse;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.security.AgentSecurityConfig;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(EbankAgentRestController.class)
@Import({AgentSecurityConfig.class, AgentExceptionHandler.class})
class EbankAgentRestControllerSecurityTest {
  @Autowired private MockMvc mockMvc;
  @MockitoBean private EBankAiAgent eBankAiAgent;
  @MockitoBean private JwtDecoder jwtDecoder;

  @Test
  void rejectsUnauthenticatedChatAndEnforcesCsrfOnNonBearerConfirm() throws Exception {
    mockMvc
        .perform(get("/chat").param("query", "Liste mes comptes").param("conversationId", "c1"))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Authentication required"))
        .andExpect(jsonPath("$.status").value(401));

    mockMvc
        .perform(
            post("/chat/confirm")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "conversationId": "c1",
                      "confirmationId": "11111111-1111-1111-1111-111111111111",
                      "approved": true
                    }
                    """))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("Access denied"))
        .andExpect(jsonPath("$.status").value(403));

    mockMvc
        .perform(
            post("/chat/confirm")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "conversationId": "c1",
                      "confirmationId": "11111111-1111-1111-1111-111111111111",
                      "approved": true
                    }
                    """))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.status").value(401));

    verifyNoInteractions(eBankAiAgent);
  }

  @Test
  void allowsAuthenticatedUserOnChatAndConfirm() throws Exception {
    when(eBankAiAgent.chat("Liste mes comptes", "c1"))
        .thenReturn(new AgentChatResponse("c1", "Voici vos comptes.", null, List.of()));
    when(eBankAiAgent.confirm("c1", "11111111-1111-1111-1111-111111111111", true))
        .thenReturn(new AgentChatResponse("c1", "Opération confirmée.", null, List.of()));

    mockMvc
        .perform(
            get("/chat")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .param("query", "Liste mes comptes")
                .param("conversationId", "c1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.answer").value("Voici vos comptes."));

    mockMvc
        .perform(
            post("/chat/confirm")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "conversationId": "c1",
                      "confirmationId": "11111111-1111-1111-1111-111111111111",
                      "approved": true
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.answer").value("Opération confirmée."));
  }

  @Test
  void allowsBearerHeaderPostWithoutCsrfToken() throws Exception {
    Jwt userJwt =
        Jwt.withTokenValue("valid-user-token")
            .header("alg", "RS256")
            .claim("sub", "user-123")
            .claim("realm_access", Map.of("roles", List.of("USER")))
            .build();
    when(jwtDecoder.decode("valid-user-token")).thenReturn(userJwt);
    when(eBankAiAgent.confirm("c1", "11111111-1111-1111-1111-111111111111", true))
        .thenReturn(new AgentChatResponse("c1", "Opération confirmée.", null, List.of()));

    mockMvc
        .perform(
            post("/chat/confirm")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-user-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "conversationId": "c1",
                      "confirmationId": "11111111-1111-1111-1111-111111111111",
                      "approved": true
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.answer").value("Opération confirmée."));
  }
}
