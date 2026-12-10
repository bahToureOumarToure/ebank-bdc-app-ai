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
    var myAccountsCall =
        new AssistantMessage.ToolCall("call-1b", "function", "account_getMyAccounts", "{}");
    var myProfileCall =
        new AssistantMessage.ToolCall("call-1c", "function", "customer_getMyProfile", "{}");

    assertFalse(configuration.bankingToolConfirmationPolicy().requiresConfirmation(toolCall, null));
    assertFalse(
        configuration.bankingToolConfirmationPolicy().requiresConfirmation(myAccountsCall, null));
    assertFalse(
        configuration.bankingToolConfirmationPolicy().requiresConfirmation(myProfileCall, null));
  }

  @Test
  void writeAndUnknownToolsRequireConfirmation() {
    var creditCall = new AssistantMessage.ToolCall("call-2", "function", "credit", "{}");
    var openMyAccountCall =
        new AssistantMessage.ToolCall("call-2b", "function", "account_openMyAccount", "{}");
    var debitMyAccountCall =
        new AssistantMessage.ToolCall("call-2c", "function", "account_debitMyAccount", "{}");
    var transferMyCall =
        new AssistantMessage.ToolCall("call-2d", "function", "account_transferFromMyAccount", "{}");
    var futureWriteCall =
        new AssistantMessage.ToolCall("call-3", "function", "deleteCustomer", "{}");

    assertTrue(
        configuration.bankingToolConfirmationPolicy().requiresConfirmation(creditCall, null));
    assertTrue(
        configuration
            .bankingToolConfirmationPolicy()
            .requiresConfirmation(openMyAccountCall, null));
    assertTrue(
        configuration
            .bankingToolConfirmationPolicy()
            .requiresConfirmation(debitMyAccountCall, null));
    assertTrue(
        configuration.bankingToolConfirmationPolicy().requiresConfirmation(transferMyCall, null));
    assertTrue(
        configuration.bankingToolConfirmationPolicy().requiresConfirmation(futureWriteCall, null));
  }
}
