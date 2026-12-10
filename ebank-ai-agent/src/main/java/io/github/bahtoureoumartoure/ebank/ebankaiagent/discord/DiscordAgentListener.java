package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.AgentChatResponse;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import java.util.List;
import java.util.Optional;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.InteractionHook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

// Écoute les messages Discord et les clics de confirmation via JDA 6 pour piloter l'agent IA.
@Component
public class DiscordAgentListener extends ListenerAdapter {
  private static final Logger LOGGER = LoggerFactory.getLogger(DiscordAgentListener.class);
  private static final int MAX_MESSAGE_LENGTH = 2000;
  private static final String CONFIRM_PREFIX = "ebank-confirm:";
  private static final String ACTION_ALLOW = "allow";
  private static final String ACTION_DENY = "deny";

  private final EBankAiAgent eBankAiAgent;

  public DiscordAgentListener(EBankAiAgent eBankAiAgent) {
    this.eBankAiAgent = eBankAiAgent;
  }

  @Override
  public void onMessageReceived(MessageReceivedEvent event) {
    if (event.getAuthor().isBot()) {
      return;
    }
    String query = event.getMessage().getContentRaw();
    if (query == null || query.isBlank()) {
      return;
    }

    // L'identifiant Discord de l'auteur isole sa session et ses confirmations en attente.
    String conversationId = event.getAuthor().getId();
    try {
      AgentChatResponse response = eBankAiAgent.chat(query, conversationId);
      String message = formatMessage(response);
      if (response.confirmationRequired()) {
        event
            .getChannel()
            .sendMessage(message)
            .setComponents(confirmationRow(conversationId, response.confirmationId()))
            .queue();
      } else {
        event.getChannel().sendMessage(message).queue();
      }
    } catch (ResponseStatusException exception) {
      LOGGER.warn(
          "Rejected Discord chat request for user={}: {}",
          conversationId,
          exception.getStatusCode());
      event.getChannel().sendMessage(formatChatStatusError(exception)).queue();
    } catch (RuntimeException exception) {
      // Ne jamais exposer les détails internes ou la pile d'erreur à l'utilisateur Discord.
      LOGGER.error("Unexpected error while handling Discord message", exception);
      event
          .getChannel()
          .sendMessage("Une erreur est survenue lors du traitement de votre demande.")
          .queue();
    }
  }

  @Override
  public void onButtonInteraction(ButtonInteractionEvent event) {
    Optional<ParsedButton> parsedOptional = parseButtonId(event.getComponentId());
    if (parsedOptional.isEmpty()) {
      return;
    }
    ParsedButton parsed = parsedOptional.get();

    // Empêche tout autre utilisateur du salon de valider ou refuser une opération à la place de
    // l'auteur.
    if (!event.getUser().getId().equals(parsed.ownerUserId())) {
      event
          .reply("Seul l'auteur de la demande peut confirmer ou refuser cette opération.")
          .setEphemeral(true)
          .queue();
      return;
    }

    // Acquitte l'interaction dans les 3 secondes exigées par Discord avant l'appel potentiellement
    // long au LLM.
    event
        .deferEdit()
        .queue(hook ->
            resolveConfirmation(
                hook, parsed.ownerUserId(), parsed.confirmationId(), parsed.approved()));
  }

  private void resolveConfirmation(
      InteractionHook hook, String ownerUserId, String confirmationId, boolean approved) {
    try {
      AgentChatResponse result = eBankAiAgent.confirm(ownerUserId, confirmationId, approved);
      String message = formatMessage(result);
      if (result.confirmationRequired()) {
        // Si un autre tool d'écriture suit, conserve des boutons liés au nouvel identifiant.
        hook.editOriginal(message)
            .setComponents(confirmationRow(ownerUserId, result.confirmationId()))
            .queue();
      } else {
        // Retire les boutons une fois la demande résolue pour éviter un second clic trompeur.
        hook.editOriginal(message).setComponents(List.of()).queue();
      }
    } catch (ResponseStatusException exception) {
      LOGGER.warn(
          "Rejected Discord confirmation for user={}: {}", ownerUserId, exception.getStatusCode());
      hook.editOriginal(formatConfirmStatusError(exception)).setComponents(List.of()).queue();
    } catch (RuntimeException exception) {
      LOGGER.error("Unexpected error while confirming Discord tool action", exception);
      hook.editOriginal("Une erreur est survenue lors de la validation de l'opération.")
          .setComponents(List.of())
          .queue();
    }
  }

  private ActionRow confirmationRow(String userId, String confirmationId) {
    return ActionRow.of(
        Button.success(buttonId(ACTION_ALLOW, userId, confirmationId), "Confirmer"),
        Button.danger(buttonId(ACTION_DENY, userId, confirmationId), "Refuser"));
  }

  private static String buttonId(String action, String userId, String confirmationId) {
    return CONFIRM_PREFIX + action + ":" + userId + ":" + confirmationId;
  }

  private static Optional<ParsedButton> parseButtonId(String componentId) {
    if (componentId == null || !componentId.startsWith(CONFIRM_PREFIX)) {
      return Optional.empty();
    }
    String[] parts = componentId.split(":", -1);
    if (parts.length != 4 || parts[2].isBlank() || parts[3].isBlank()) {
      return Optional.empty();
    }
    boolean approved;
    if (ACTION_ALLOW.equals(parts[1])) {
      approved = true;
    } else if (ACTION_DENY.equals(parts[1])) {
      approved = false;
    } else {
      return Optional.empty();
    }
    return Optional.of(new ParsedButton(approved, parts[2], parts[3]));
  }

  private static String formatMessage(AgentChatResponse response) {
    StringBuilder builder = new StringBuilder();
    if (response.answer() != null && !response.answer().isBlank()) {
      builder.append(response.answer());
    }
    if (response.confirmationRequired()) {
      if (!builder.isEmpty()) {
        builder.append("\n");
      }
      builder.append("Opérations à vérifier :");
      for (AgentChatResponse.PendingToolCall toolCall : response.pendingToolCalls()) {
        builder.append("\n- ").append(toolCall.name()).append(" ").append(toolCall.arguments());
      }
    }
    String text = builder.isEmpty() ? "Réponse vide." : builder.toString();
    return truncate(text);
  }

  private static String truncate(String text) {
    if (text.length() <= MAX_MESSAGE_LENGTH) {
      return text;
    }
    // Respecte la limite stricte de 2000 caractères par message imposée par l'API Discord.
    return text.substring(0, MAX_MESSAGE_LENGTH - 3) + "...";
  }

  private static String formatChatStatusError(ResponseStatusException exception) {
    if (exception.getStatusCode().equals(HttpStatus.CONFLICT)) {
      return "Une confirmation est déjà en attente. Utilisez les boutons Confirmer ou Refuser avant d'envoyer un nouveau message.";
    }
    if (exception.getStatusCode().equals(HttpStatus.BAD_REQUEST)) {
      return "Votre message est vide ou dépasse la taille maximale autorisée (4 000 caractères).";
    }
    return "Votre demande n'a pas pu être traitée.";
  }

  private static String formatConfirmStatusError(ResponseStatusException exception) {
    if (exception.getStatusCode().equals(HttpStatus.GONE)) {
      return "Cette demande de confirmation a expiré. Relancez votre demande si besoin.";
    }
    if (exception.getStatusCode().equals(HttpStatus.NOT_FOUND)
        || exception.getStatusCode().equals(HttpStatus.CONFLICT)) {
      return "Cette demande de confirmation n'est plus active ou a déjà été traitée.";
    }
    return "La confirmation n'a pas pu être traitée.";
  }

  private record ParsedButton(boolean approved, String ownerUserId, String confirmationId) {}
}
