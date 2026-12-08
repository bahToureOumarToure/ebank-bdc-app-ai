package io.github.bahtoureoumartoure.ebank.ebankaiagent.agents;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Component;

@Component
public class EBankAiAgent {
  private final ChatClient chatClient;

  public EBankAiAgent(
      ChatClient.Builder chatClientBuilder, ToolCallbackProvider tools, ChatMemory chatMemory) {
    this.chatClient =
        chatClientBuilder
            .defaultTools(tools)
            //   .defaultSystem("" + "")
            .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
            .build();
  }

  public String chat(String query) {
    return chatClient
        .prompt(query)
        .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, "C1"))
        .call()
        .content();
  }
}
