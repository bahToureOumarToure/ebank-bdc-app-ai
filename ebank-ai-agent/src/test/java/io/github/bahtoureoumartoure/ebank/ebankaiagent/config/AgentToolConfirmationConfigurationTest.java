package io.github.bahtoureoumartoure.ebank.ebankaiagent.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;

class AgentToolConfirmationConfigurationTest {
  private final AgentToolConfirmationConfiguration configuration =
      new AgentToolConfirmationConfiguration();

  @Test
  void readToolsDoNotRequireConfirmationEvenWhenNamesAreQualified() {
    var toolCall =
        new AssistantMessage.ToolCall(
            "call-1", "function", "account_getAccountById", "{\"accountId\":\"A-1\"}");

    assertFalse(configuration.bankingToolConfirmationPolicy().requiresConfirmation(toolCall, null));
  }

  @Test
  void writeAndUnknownToolsRequireConfirmation() {
    var creditCall = new AssistantMessage.ToolCall("call-2", "function", "credit", "{}");
    var futureWriteCall =
        new AssistantMessage.ToolCall("call-3", "function", "deleteCustomer", "{}");

    assertTrue(
        configuration.bankingToolConfirmationPolicy().requiresConfirmation(creditCall, null));
    assertTrue(
        configuration.bankingToolConfirmationPolicy().requiresConfirmation(futureWriteCall, null));
  }
}
