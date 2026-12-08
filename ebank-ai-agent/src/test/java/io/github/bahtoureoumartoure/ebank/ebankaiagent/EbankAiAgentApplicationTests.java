package io.github.bahtoureoumartoure.ebank.ebankaiagent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.zgamelogic.discord.components.DiscordBot;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
@ActiveProfiles("test")
@Import(EbankAiAgentApplicationTests.TestToolConfiguration.class)
class EbankAiAgentApplicationTests {
  private static final AtomicInteger TOOL_EXECUTIONS = new AtomicInteger();

  // Ces substituts évitent tout appel à des services externes pendant les tests.
  @MockitoBean private ChatModel chatModel;

  @MockitoBean private DiscordBot discordBot;

  @Autowired private EBankAiAgent agent;

  @BeforeEach
  void configureMockChatModel() {
    when(chatModel.getOptions()).thenReturn(ToolCallingChatOptions.builder().build());
    TOOL_EXECUTIONS.set(0);
  }

  @TestConfiguration
  static class TestToolConfiguration {
    @Bean
    ToolCallbackProvider toolCallbackProvider() {
      return () -> new ToolCallback[] {new TestCreditTool()};
    }
  }

  private static final class TestCreditTool implements ToolCallback {
    @Override
    public ToolDefinition getToolDefinition() {
      return ToolDefinition.builder()
          .name("credit")
          .description("Adds funds to a test account.")
          .inputSchema(
              """
              {
                "type": "object",
                "properties": {
                  "accountId": {"type": "string"},
                  "amount": {"type": "number"}
                },
                "required": ["accountId", "amount"]
              }
              """)
          .build();
    }

    @Override
    public String call(String input) {
      TOOL_EXECUTIONS.incrementAndGet();
      return "credited";
    }
  }

  @Test
  void contextLoads() {}

  @Test
  void rejectsInvalidConversationIdsAndOversizedMessagesBeforeCallingTheModel() {
    assertThrows(
        ResponseStatusException.class, () -> agent.chat("Bonjour", "invalid/conversation"));
    assertThrows(
        ResponseStatusException.class, () -> agent.chat("x".repeat(4001), "valid-conversation"));
  }

  @Test
  void sessionHistoryIsScopedToTheProvidedConversationId() {
    List<Prompt> prompts = new ArrayList<>();
    when(chatModel.call(any(Prompt.class)))
        .thenAnswer(invocation -> {
          prompts.add(invocation.getArgument(0));
          return new ChatResponse(
              List.of(new Generation(new AssistantMessage("Réponse de test."))));
        });

    assertEquals("Réponse de test.", agent.chat("Question privée", "conversation-one").answer());
    agent.chat("Question suivante", "conversation-one");
    agent.chat("Nouvelle conversation", "conversation-two");

    assertEquals(3, prompts.size());
    assertTrue(prompts.get(1).getContents().contains("Question privée"));
    assertFalse(prompts.get(2).getContents().contains("Question privée"));
    assertTrue(prompts.get(0).getSystemMessage().getText().contains("assistant bancaire"));
  }

  @Test
  void writeToolsWaitForAnExplicitApproval() {
    when(chatModel.call(any(Prompt.class)))
        .thenReturn(
            toolCallResponse(),
            new ChatResponse(
                List.of(new Generation(new AssistantMessage("Opération effectuée.")))));

    var pending = agent.chat("Crédite le compte A-1 de 10.", "approval-session");

    assertTrue(
        pending.confirmationRequired(), pending + " tool executions=" + TOOL_EXECUTIONS.get());
    assertEquals(0, TOOL_EXECUTIONS.get());
    assertEquals("credit", pending.pendingToolCalls().get(0).name());
    assertThrows(
        ResponseStatusException.class, () -> agent.chat("Autre opération", "approval-session"));

    var completed = agent.confirm("approval-session", pending.confirmationId(), true);

    assertFalse(completed.confirmationRequired());
    assertEquals(1, TOOL_EXECUTIONS.get());
    assertThrows(
        ResponseStatusException.class,
        () -> agent.confirm("approval-session", pending.confirmationId(), true));
    assertEquals(1, TOOL_EXECUTIONS.get());
  }

  @Test
  void deniedWriteToolsAreNeverExecuted() {
    when(chatModel.call(any(Prompt.class)))
        .thenReturn(
            toolCallResponse(),
            new ChatResponse(List.of(new Generation(new AssistantMessage("Opération refusée.")))));

    var pending = agent.chat("Crédite le compte A-1 de 10.", "denial-session");
    var completed = agent.confirm("denial-session", pending.confirmationId(), false);

    assertFalse(completed.confirmationRequired());
    assertEquals(0, TOOL_EXECUTIONS.get());
  }

  private static ChatResponse toolCallResponse() {
    AssistantMessage message =
        AssistantMessage.builder()
            .toolCalls(
                List.of(
                    new AssistantMessage.ToolCall(
                        "credit-call",
                        "function",
                        "credit",
                        "{\"accountId\":\"A-1\",\"amount\":10}")))
            .build();
    return new ChatResponse(
        List.of(
            new Generation(
                message, ChatGenerationMetadata.builder().finishReason("tool_calls").build())));
  }
}
