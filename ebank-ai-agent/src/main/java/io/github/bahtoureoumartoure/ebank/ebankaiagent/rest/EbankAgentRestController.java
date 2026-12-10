package io.github.bahtoureoumartoure.ebank.ebankaiagent.rest;

import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.AgentChatResponse;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.ToolConfirmationRequest;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.discord.DiscordIdentityLinkService;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.discord.DiscordLinkCodeResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
public class EbankAgentRestController {
  private static final int MAX_CONVERSATION_ID_LENGTH = 128;

  private final EBankAiAgent eBankAiAgent;
  private final DiscordIdentityLinkService discordIdentityLinkService;

  public EbankAgentRestController(
      EBankAiAgent eBankAiAgent, DiscordIdentityLinkService discordIdentityLinkService) {
    this.eBankAiAgent = eBankAiAgent;
    this.discordIdentityLinkService = discordIdentityLinkService;
  }

  @GetMapping("/chat")
  // Cloisone systématiquement la session de chat par l'identité JWT (sub) de l'utilisateur.
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AgentChatResponse chat(
      // Une limite évite d'envoyer des entrées arbitrairement longues au modèle distant.
      @RequestParam @NotBlank @Size(max = 4000) String query,
      @RequestParam(required = false) @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9._:-]+")
          String conversationId,
      Authentication authentication) {
    String userSub = currentUserSub(authentication);
    String scopedConversationId = scopeConversationId(userSub, conversationId);
    return eBankAiAgent.chat(query, scopedConversationId);
  }

  @PostMapping("/chat/confirm")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AgentChatResponse confirm(
      @Valid @RequestBody ToolConfirmationRequest request, Authentication authentication) {
    String userSub = currentUserSub(authentication);
    String scopedConversationId =
        scopeConfirmationConversationId(userSub, request.conversationId());
    return eBankAiAgent.confirm(scopedConversationId, request.confirmationId(), request.approved());
  }

  @PostMapping("/chat/discord-link-code")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public DiscordLinkCodeResponse generateDiscordLinkCode(Authentication authentication) {
    return discordIdentityLinkService.generateOneTimeCode(currentUserSub(authentication));
  }

  private static String currentUserSub(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new AccessDeniedException("Authenticated user identity is missing");
    }
    String sub =
        authentication instanceof JwtAuthenticationToken jwtAuthentication
            ? jwtAuthentication.getToken().getSubject()
            : authentication.getName();
    if (sub == null || sub.isBlank()) {
      throw new AccessDeniedException("Authenticated user identity is missing");
    }
    return sub;
  }

  private static String scopeConversationId(String userSub, String rawConversationId) {
    String safeSub = safeSegment(userSub, 63);
    String suffix =
        rawConversationId == null || rawConversationId.isBlank() ? "default" : rawConversationId;
    String combined = safeSub + ":" + suffix;
    return combined.length() > MAX_CONVERSATION_ID_LENGTH
        ? combined.substring(0, MAX_CONVERSATION_ID_LENGTH)
        : combined;
  }

  private static String scopeConfirmationConversationId(String userSub, String rawConversationId) {
    String prefix = safeSegment(userSub, 63) + ":";
    if (rawConversationId.startsWith(prefix)
        && rawConversationId.length() <= MAX_CONVERSATION_ID_LENGTH) {
      return rawConversationId;
    }
    return scopeConversationId(userSub, rawConversationId);
  }

  private static String safeSegment(String value, int maxLength) {
    String normalized = value.replaceAll("[^A-Za-z0-9._-]", "_");
    return normalized.length() > maxLength ? normalized.substring(0, maxLength) : normalized;
  }
}
