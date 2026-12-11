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
import io.github.bahtoureoumartoure.ebank.ebankaiagent.discord.DiscordIdentityLinkService;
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
@Import({AgentSecurityConfig.class, AgentExceptionHandler.class, DiscordIdentityLinkService.class})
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
  void allowsAuthenticatedUserOnChatAndConfirmAndIsolatesByJwtSub() throws Exception {
    when(eBankAiAgent.chat("Liste mes comptes", "user-1:c1"))
        .thenReturn(new AgentChatResponse("user-1:c1", "Voici vos comptes.", null, List.of()));
    when(eBankAiAgent.chat("Liste mes comptes", "user-1:default"))
        .thenReturn(
            new AgentChatResponse("user-1:default", "Session par défaut.", null, List.of()));
    when(eBankAiAgent.chat("Liste mes comptes", "user-2:c1"))
        .thenReturn(new AgentChatResponse("user-2:c1", "Comptes utilisateur 2.", null, List.of()));
    when(eBankAiAgent.confirm("user-1:c1", "11111111-1111-1111-1111-111111111111", true))
        .thenReturn(new AgentChatResponse("user-1:c1", "Opération confirmée.", null, List.of()));

    mockMvc
        .perform(
            get("/chat")
                .with(
                    jwt()
                        .jwt(j -> j.subject("user-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .param("query", "Liste mes comptes")
                .param("conversationId", "c1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.conversationId").value("user-1:c1"))
        .andExpect(jsonPath("$.answer").value("Voici vos comptes."));

    mockMvc
        .perform(
            get("/chat")
                .with(
                    jwt()
                        .jwt(j -> j.subject("user-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .param("query", "Liste mes comptes"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.conversationId").value("user-1:default"));

    mockMvc
        .perform(
            get("/chat")
                .with(
                    jwt()
                        .jwt(j -> j.subject("user-2"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .param("query", "Liste mes comptes")
                .param("conversationId", "c1"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.conversationId").value("user-2:c1"))
        .andExpect(jsonPath("$.answer").value("Comptes utilisateur 2."));

    mockMvc
        .perform(
            post("/chat/confirm")
                .with(
                    jwt()
                        .jwt(j -> j.subject("user-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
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
  void allowsBearerHeaderPostWithoutCsrfTokenAndGeneratesDiscordLinkCode() throws Exception {
    Jwt userJwt =
        Jwt.withTokenValue("valid-user-token")
            .header("alg", "RS256")
            .claim("sub", "user-123")
            .claim("realm_access", Map.of("roles", List.of("USER")))
            .build();
    when(jwtDecoder.decode("valid-user-token")).thenReturn(userJwt);
    when(eBankAiAgent.confirm("user-123:c1", "11111111-1111-1111-1111-111111111111", true))
        .thenReturn(new AgentChatResponse("user-123:c1", "Opération confirmée.", null, List.of()));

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

    mockMvc
        .perform(
            post("/chat/discord-link-code")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-user-token"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").isNotEmpty())
        .andExpect(jsonPath("$.expiresAt").isNotEmpty());
  }

  @Test
  void mapsLlmMcpAndResponseStatusErrorsToProblemDetail() throws Exception {
    when(eBankAiAgent.chat("auth-fail", "user-1:default"))
        .thenThrow(
            com.openai.errors.UnauthorizedException.builder()
                .headers(com.openai.core.http.Headers.builder().build())
                .build());
    when(eBankAiAgent.chat("transient-fail", "user-1:default"))
        .thenThrow(new org.springframework.web.client.ResourceAccessException("timeout"));
    when(eBankAiAgent.chat("mcp-fail", "user-1:default"))
        .thenThrow(
            new RuntimeException(
                "Client failed to initialize listing tools",
                new io.modelcontextprotocol.client.transport
                    .McpHttpClientTransportAuthorizationException(
                    "Authorization error", null, null)));
    when(eBankAiAgent.chat("conflict-fail", "user-1:default"))
        .thenThrow(
            new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT,
                "Resolve the pending tool confirmation before sending another message."));

    mockMvc
        .perform(
            get("/chat")
                .with(
                    jwt()
                        .jwt(j -> j.subject("user-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .param("query", "auth-fail"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("LLM provider unavailable"))
        .andExpect(
            jsonPath("$.detail")
                .value(
                    "Le fournisseur LLM (Groq) a refusé l'authentification. Vérifiez GROQ_API_KEY."));

    mockMvc
        .perform(
            get("/chat")
                .with(
                    jwt()
                        .jwt(j -> j.subject("user-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .param("query", "transient-fail"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("LLM provider unavailable"));

    mockMvc
        .perform(
            get("/chat")
                .with(
                    jwt()
                        .jwt(j -> j.subject("user-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .param("query", "mcp-fail"))
        .andExpect(status().isBadGateway())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.title").value("MCP authorization error"));

    mockMvc
        .perform(
            get("/chat")
                .with(
                    jwt()
                        .jwt(j -> j.subject("user-1"))
                        .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                .param("query", "conflict-fail"))
        .andExpect(status().isConflict())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(
            jsonPath("$.detail")
                .value("Resolve the pending tool confirmation before sending another message."));
  }
}
