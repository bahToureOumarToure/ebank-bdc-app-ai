package io.github.bahtoureoumartoure.ebank.ebankaiagent.rest;

import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.AgentChatResponse;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.ToolConfirmationRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
public class EbankAgentRestController {
  private final EBankAiAgent eBankAiAgent;

  public EbankAgentRestController(EBankAiAgent eBankAiAgent) {
    this.eBankAiAgent = eBankAiAgent;
  }

  @GetMapping("/chat")
  // Exige un utilisateur authentifié (USER ou ADMIN) pour dialoguer avec l'assistant bancaire.
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AgentChatResponse chat(
      // Une limite évite d'envoyer des entrées arbitrairement longues au modèle distant.
      @RequestParam @NotBlank @Size(max = 4000) String query,
      @RequestParam @NotBlank @Size(max = 128) @Pattern(regexp = "[A-Za-z0-9._:-]+")
          String conversationId) {
    return eBankAiAgent.chat(query, conversationId);
  }

  @PostMapping("/chat/confirm")
  @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
  public AgentChatResponse confirm(@Valid @RequestBody ToolConfirmationRequest request) {
    return eBankAiAgent.confirm(
        request.conversationId(), request.confirmationId(), request.approved());
  }
}
