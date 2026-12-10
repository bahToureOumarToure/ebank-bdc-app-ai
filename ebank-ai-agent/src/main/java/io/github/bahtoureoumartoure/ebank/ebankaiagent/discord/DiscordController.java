package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import com.zgamelogic.discord.annotations.DiscordMapping;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.AgentChatResponse;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;

@com.zgamelogic.discord.annotations.DiscordController
public class DiscordController {
  private EBankAiAgent eBankAiAgent;

  public DiscordController(EBankAiAgent eBankAiAgent) {
    this.eBankAiAgent = eBankAiAgent;
  }

  @DiscordMapping
  private void perform(MessageReceivedEvent event) {
    if (event.getAuthor().isBot()) return;
    String query = event.getMessage().getContentRaw();
    // L'identifiant Discord de l'auteur isole sa mémoire des autres conversations.
    AgentChatResponse response = eBankAiAgent.chat(query, event.getAuthor().getId());
    String message = response.answer();
    if (response.confirmationRequired()) {
      message += "\nOpérations à vérifier :";
      for (AgentChatResponse.PendingToolCall toolCall : response.pendingToolCalls()) {
        message += "\n- " + toolCall.name() + " " + toolCall.arguments();
      }
      message += "\nConfirmation requise. Identifiant : " + response.confirmationId();
      message +=
          "\nConversation : "
              + response.conversationId()
              + ". Confirmez ou refusez via POST /chat/confirm.";
    }
    event.getChannel().sendMessage(message).queue();
  }
}
