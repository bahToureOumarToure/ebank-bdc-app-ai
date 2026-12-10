package io.github.bahtoureoumartoure.ebank.ebankaiagent.agents;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallDecision;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class EBankAiAgent {
  private static final Logger LOGGER = LoggerFactory.getLogger(EBankAiAgent.class);
  private static final Duration CONFIRMATION_TTL = Duration.ofMinutes(15);
  private static final Pattern CONVERSATION_ID_PATTERN = Pattern.compile("[A-Za-z0-9._:-]{1,128}");

  private final ChatClient chatClient;
  private final ToolCallbackProvider toolCallbackProvider;
  private final ToolCallingManager toolCallingManager;
  private final Map<String, PendingApproval> pendingApprovals = new ConcurrentHashMap<>();
  private final Map<String, ReentrantLock> sessionLocks = new ConcurrentHashMap<>();

  public EBankAiAgent(
      ChatClient.Builder chatClientBuilder,
      ToolCallbackProvider toolCallbackProvider,
      ToolCallingManager toolCallingManager,
      SessionService sessionService,
      @org.springframework.beans.factory.annotation.Value("classpath:prompts/system.st")
          Resource systemPrompt) {
    this.toolCallbackProvider = toolCallbackProvider;
    this.toolCallingManager = toolCallingManager;
    try {
      String systemText = systemPrompt.getContentAsString(StandardCharsets.UTF_8);
      List<Advisor> advisors = new ArrayList<>();
      advisors.add(ToolCallingAdvisor.builder().toolCallingManager(toolCallingManager).build());
      advisors.addAll(SessionAdvisors.builder(sessionService).build());
      this.chatClient =
          chatClientBuilder
              .defaultTools(toolCallbackProvider)
              .defaultSystem(systemText)
              .defaultAdvisors(advisors.toArray(Advisor[]::new))
              .build();
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to load the banking agent system prompt", exception);
    }
  }

  public AgentChatResponse chat(String query, String conversationId) {
    validateChatRequest(query, conversationId);
    return withSessionLock(
        conversationId,
        () -> {
          discardExpiredApproval(conversationId);
          if (pendingApprovals.containsKey(conversationId)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Resolve the pending tool confirmation before sending another message.");
          }

          ChatResponse response =
              chatClient
                  .prompt()
                  .user(query)
                  .advisors(SessionAdvisors.session(conversationId))
                  .call()
                  .chatResponse();
          return presentResponse(conversationId, response);
        });
  }

  private void validateChatRequest(String query, String conversationId) {
    if (query == null || query.isBlank() || query.length() > 4000) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Query must contain between 1 and 4000 characters.");
    }
    if (conversationId == null || !CONVERSATION_ID_PATTERN.matcher(conversationId).matches()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Conversation ID must contain 1 to 128 letters, digits, or . _ : - characters.");
    }
  }

  public AgentChatResponse confirm(String conversationId, String confirmationId, boolean approved) {
    return withSessionLock(
        conversationId,
        () -> {
          PendingApproval pending = pendingApprovals.get(conversationId);
          if (pending == null || !pending.confirmationId().equals(confirmationId)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "No matching tool confirmation is pending for this conversation.");
          }
          if (pending.createdAt().plus(CONFIRMATION_TTL).isBefore(Instant.now())) {
            pendingApprovals.remove(conversationId, pending);
            throw new ResponseStatusException(
                HttpStatus.GONE, "The tool confirmation has expired.");
          }

          // Retirer avant l'exécution empêche qu'une même approbation exécute deux fois
          // l'opération.
          if (!pendingApprovals.remove(conversationId, pending)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "The tool confirmation has already been resolved.");
          }

          ToolCallingChatOptions options =
              ToolCallingChatOptions.builder()
                  .toolCallbacks(List.of(toolCallbackProvider.getToolCallbacks()))
                  .build();
          List<ToolCallDecision> decisions = decisionsFor(pending.response(), approved);
          ToolExecutionResult execution =
              toolCallingManager.executeToolCalls(
                  new Prompt(List.of(), options),
                  pending.response(),
                  ToolCallDecisions.of(decisions.toArray(ToolCallDecision[]::new)));
          List<Message> history = execution.conversationHistory();
          if (history.isEmpty()) {
            throw new IllegalStateException("Confirmed tool execution returned no tool results.");
          }

          LOGGER.info(
              "Resolved agent tool confirmation: tools={}, approved={}",
              pending.toolNames(),
              approved);
          ChatResponse response =
              chatClient
                  .prompt()
                  .messages(history.get(history.size() - 1))
                  .advisors(SessionAdvisors.session(conversationId))
                  .call()
                  .chatResponse();
          return presentResponse(conversationId, response);
        });
  }

  private AgentChatResponse presentResponse(String conversationId, ChatResponse response) {
    List<String> awaitingDecision = ToolCallDecisions.awaitingDecision(response);
    String answer = response.getResult().getOutput().getText();
    if (awaitingDecision.isEmpty()) {
      return new AgentChatResponse(conversationId, answer, null, List.of());
    }

    String confirmationId = UUID.randomUUID().toString();
    var assistantMessage = response.getResult().getOutput();
    List<String> callKeys = ToolCallDecisions.toolCallKeys(assistantMessage);
    List<AgentChatResponse.PendingToolCall> pendingCalls = new ArrayList<>();
    for (int index = 0; index < assistantMessage.getToolCalls().size(); index++) {
      var toolCall = assistantMessage.getToolCalls().get(index);
      pendingCalls.add(
          new AgentChatResponse.PendingToolCall(
              callKeys.get(index), toolCall.name(), toolCall.arguments()));
    }
    PendingApproval pending =
        new PendingApproval(
            confirmationId,
            response,
            Instant.now(),
            pendingCalls.stream().map(AgentChatResponse.PendingToolCall::name).toList());
    if (pendingApprovals.putIfAbsent(conversationId, pending) != null) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "A tool confirmation is already pending for this conversation.");
    }

    LOGGER.info("Agent requested confirmation for tools={}", pending.toolNames());
    String confirmationMessage =
        answer == null || answer.isBlank()
            ? "Vérifiez les opérations ci-dessous, puis confirmez ou refusez-les."
            : answer;
    return new AgentChatResponse(conversationId, confirmationMessage, confirmationId, pendingCalls);
  }

  private List<ToolCallDecision> decisionsFor(ChatResponse response, boolean approved) {
    return ToolCallDecisions.toolCallKeys(response.getResult().getOutput()).stream()
        .map(key ->
            approved
                ? ToolCallDecision.allow(key)
                : ToolCallDecision.deny(key, "L'utilisateur a refusé cette opération."))
        .toList();
  }

  private void discardExpiredApproval(String conversationId) {
    PendingApproval pending = pendingApprovals.get(conversationId);
    if (pending != null && pending.createdAt().plus(CONFIRMATION_TTL).isBefore(Instant.now())) {
      pendingApprovals.remove(conversationId, pending);
    }
  }

  private <T> T withSessionLock(String conversationId, Supplier<T> action) {
    ReentrantLock lock =
        sessionLocks.computeIfAbsent(conversationId, ignored -> new ReentrantLock());
    lock.lock();
    try {
      return action.get();
    } finally {
      lock.unlock();
    }
  }

  private record PendingApproval(
      String confirmationId, ChatResponse response, Instant createdAt, List<String> toolNames) {}
}
