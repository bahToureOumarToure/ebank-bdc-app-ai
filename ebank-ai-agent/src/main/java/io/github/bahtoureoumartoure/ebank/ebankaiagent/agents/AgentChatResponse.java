package io.github.bahtoureoumartoure.ebank.ebankaiagent.agents;

import java.util.List;

public record AgentChatResponse(
    String conversationId,
    String answer,
    String confirmationId,
    boolean confirmationRequired,
    List<PendingToolCall> pendingToolCalls) {

  public AgentChatResponse(
      String conversationId,
      String answer,
      String confirmationId,
      List<PendingToolCall> pendingToolCalls) {
    this(conversationId, answer, confirmationId, confirmationId != null, pendingToolCalls);
  }

  public AgentChatResponse {
    pendingToolCalls = List.copyOf(pendingToolCalls);
  }

  public record PendingToolCall(String key, String name, String arguments) {}
}
