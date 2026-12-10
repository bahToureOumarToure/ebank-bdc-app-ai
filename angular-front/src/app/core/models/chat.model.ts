export interface PendingToolCall {
  key: string;
  name: string;
  arguments: string;
}

export interface AgentChatResponse {
  conversationId: string;
  answer: string;
  confirmationId: string | null;
  confirmationRequired?: boolean;
  pendingToolCalls: PendingToolCall[];
}

export interface ToolConfirmationRequest {
  conversationId: string;
  confirmationId: string;
  approved: boolean;
}

export interface ChatMessage {
  id: string;
  sender: 'user' | 'assistant';
  text: string;
  timestamp: string;
  confirmationId?: string | null;
  pendingToolCalls?: PendingToolCall[];
}

export interface DiscordLinkCodeResponse {
  code: string;
  expiresAt: string;
}
