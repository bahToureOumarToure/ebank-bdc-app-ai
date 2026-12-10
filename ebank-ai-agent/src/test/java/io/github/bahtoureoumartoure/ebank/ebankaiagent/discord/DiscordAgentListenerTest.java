package io.github.bahtoureoumartoure.ebank.ebankaiagent.discord;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.AgentChatResponse;
import io.github.bahtoureoumartoure.ebank.ebankaiagent.agents.EBankAiAgent;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import net.dv8tion.jda.api.components.MessageTopLevelComponent;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.unions.MessageChannelUnion;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.interactions.InteractionHook;
import net.dv8tion.jda.api.requests.restaction.MessageCreateAction;
import net.dv8tion.jda.api.requests.restaction.WebhookMessageEditAction;
import net.dv8tion.jda.api.requests.restaction.interactions.MessageEditCallbackAction;
import net.dv8tion.jda.api.requests.restaction.interactions.ReplyCallbackAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class DiscordAgentListenerTest {
  private EBankAiAgent agent;
  private DiscordIdentityLinkService linkService;
  private DiscordAgentListener listener;

  @BeforeEach
  void setUp() {
    agent = mock(EBankAiAgent.class);
    linkService = new DiscordIdentityLinkService();
    linkUser("sub-42", "discord-42");
    linkUser("sub-43", "discord-43");
    listener = new DiscordAgentListener(agent, linkService);
  }

  private void linkUser(String keycloakSub, String discordUserId) {
    DiscordLinkCodeResponse code = linkService.generateOneTimeCode(keycloakSub);
    linkService.redeemCode(discordUserId, code.code());
  }

  @Test
  void ignoresBotAndBlankMessages() {
    MessageReceivedEvent botEvent = messageEvent("user-1", true, "Bonjour");
    MessageReceivedEvent blankEvent = messageEvent("user-2", false, "   ");

    listener.onMessageReceived(botEvent);
    listener.onMessageReceived(blankEvent);

    verifyNoInteractions(agent);
  }

  @Test
  void rejectsUnlinkedDiscordUserAndAllowsOneTimeCodeLinking() {
    MessageReceivedEvent unlinkedEvent = messageEvent("unlinked-99", false, "Montre mes comptes");
    MessageCreateAction unlinkedAction = mockChannelAction(unlinkedEvent);

    listener.onMessageReceived(unlinkedEvent);

    ArgumentCaptor<String> refusalCaptor = ArgumentCaptor.forClass(String.class);
    verify(unlinkedEvent.getChannel()).sendMessage(refusalCaptor.capture());
    assertTrue(refusalCaptor.getValue().contains("!link"));
    verify(unlinkedAction).queue();
    verifyNoInteractions(agent);

    MessageReceivedEvent invalidLink = messageEvent("unlinked-99", false, "!link WRONGCODE");
    MessageCreateAction invalidAction = mockChannelAction(invalidLink);
    listener.onMessageReceived(invalidLink);
    verify(invalidLink.getChannel())
        .sendMessage("Code de liaison invalide, déjà utilisé ou expiré.");
    verify(invalidAction).queue();
    verifyNoInteractions(agent);

    DiscordLinkCodeResponse oneTimeCode = linkService.generateOneTimeCode("sub-99");
    MessageReceivedEvent linkEvent =
        messageEvent("unlinked-99", false, "!link " + oneTimeCode.code());
    MessageCreateAction linkAction = mockChannelAction(linkEvent);
    listener.onMessageReceived(linkEvent);
    verify(linkEvent.getChannel())
        .sendMessage("Votre compte Discord est désormais lié à votre profil bancaire.");
    verify(linkAction).queue();

    MessageReceivedEvent linkedChat = messageEvent("unlinked-99", false, "Liste mes comptes");
    MessageCreateAction chatAction = mockChannelAction(linkedChat);
    when(agent.chat("Liste mes comptes", "sub-99:discord:unlinked-99"))
        .thenReturn(
            new AgentChatResponse(
                "sub-99:discord:unlinked-99", "Voici vos comptes.", null, List.of()));
    listener.onMessageReceived(linkedChat);
    verify(agent).chat("Liste mes comptes", "sub-99:discord:unlinked-99");
    verify(chatAction).queue();
  }

  @Test
  void forwardsTextMessageAndSendsReadAnswerWithoutButtons() {
    MessageReceivedEvent event = messageEvent("discord-42", false, "Liste mes comptes");
    MessageCreateAction action = mockChannelAction(event);
    when(agent.chat("Liste mes comptes", "sub-42:discord:discord-42"))
        .thenReturn(
            new AgentChatResponse(
                "sub-42:discord:discord-42", "Voici vos comptes.", null, List.of()));

    listener.onMessageReceived(event);

    verify(event.getChannel()).sendMessage("Voici vos comptes.");
    verify(action, never()).setComponents(any(MessageTopLevelComponent[].class));
    verify(action).queue();
  }

  @Test
  void sendsConfirmationButtonsWhenConfirmationIsRequired() {
    MessageReceivedEvent event = messageEvent("discord-42", false, "Crédite A-1 de 50");
    MessageCreateAction action = mockChannelAction(event);
    when(agent.chat("Crédite A-1 de 50", "sub-42:discord:discord-42"))
        .thenReturn(
            new AgentChatResponse(
                "sub-42:discord:discord-42",
                "Confirmez-vous ce crédit ?",
                "conf-123",
                List.of(
                    new AgentChatResponse.PendingToolCall(
                        "k1", "creditMyAccount", "{\"amount\":50}"))));

    listener.onMessageReceived(event);

    ArgumentCaptor<String> textCaptor = ArgumentCaptor.forClass(String.class);
    verify(event.getChannel()).sendMessage(textCaptor.capture());
    assertTrue(textCaptor.getValue().contains("Confirmez-vous ce crédit ?"));
    assertTrue(textCaptor.getValue().contains("creditMyAccount"));

    ArgumentCaptor<MessageTopLevelComponent> rowCaptor =
        ArgumentCaptor.forClass(MessageTopLevelComponent.class);
    verify(action).setComponents(rowCaptor.capture());
    ActionRow row = (ActionRow) rowCaptor.getValue();
    List<Button> buttons = row.getButtons();
    assertEquals(2, buttons.size());
    assertEquals("ebank-confirm:allow:discord-42:conf-123", buttons.get(0).getCustomId());
    assertEquals("Confirmer", buttons.get(0).getLabel());
    assertEquals("ebank-confirm:deny:discord-42:conf-123", buttons.get(1).getCustomId());
    assertEquals("Refuser", buttons.get(1).getLabel());
    verify(action).queue();
  }

  @Test
  @SuppressWarnings("unchecked")
  void authorApprovalExecutesConfirmAndClearsButtons() {
    ButtonInteractionEvent event =
        buttonEvent("ebank-confirm:allow:discord-42:conf-123", "discord-42");
    InteractionHook hook = mockDeferredEdit(event);
    WebhookMessageEditAction<Message> editAction = mockHookEdit(hook);
    when(agent.confirm("sub-42:discord:discord-42", "conf-123", true))
        .thenReturn(
            new AgentChatResponse(
                "sub-42:discord:discord-42", "Crédit effectué.", null, List.of()));

    listener.onButtonInteraction(event);

    verify(agent).confirm("sub-42:discord:discord-42", "conf-123", true);
    verify(hook).editOriginal("Crédit effectué.");
    verify(editAction).setComponents(List.of());
    verify(editAction).queue();
  }

  @Test
  @SuppressWarnings("unchecked")
  void authorDenialExecutesDenyAndClearsButtons() {
    ButtonInteractionEvent event =
        buttonEvent("ebank-confirm:deny:discord-42:conf-123", "discord-42");
    InteractionHook hook = mockDeferredEdit(event);
    WebhookMessageEditAction<Message> editAction = mockHookEdit(hook);
    when(agent.confirm("sub-42:discord:discord-42", "conf-123", false))
        .thenReturn(
            new AgentChatResponse(
                "sub-42:discord:discord-42", "Opération annulée.", null, List.of()));

    listener.onButtonInteraction(event);

    verify(agent).confirm("sub-42:discord:discord-42", "conf-123", false);
    verify(hook).editOriginal("Opération annulée.");
    verify(editAction).setComponents(List.of());
    verify(editAction).queue();
  }

  @Test
  void rejectsOtherUsersFromConfirmingWithEphemeralReply() {
    ButtonInteractionEvent event =
        buttonEvent("ebank-confirm:allow:discord-42:conf-123", "intruder-99");
    ReplyCallbackAction replyAction = mock(ReplyCallbackAction.class);
    when(event.reply(anyString())).thenReturn(replyAction);
    when(replyAction.setEphemeral(true)).thenReturn(replyAction);

    listener.onButtonInteraction(event);

    verify(replyAction).setEphemeral(true);
    verify(replyAction).queue();
    verifyNoInteractions(agent);
  }

  @Test
  void ignoresForeignAndMalformedButtonIds() {
    ButtonInteractionEvent foreign = buttonEvent("other-plugin:action", "discord-42");
    ButtonInteractionEvent malformed = buttonEvent("ebank-confirm:allow:only-two", "discord-42");
    ButtonInteractionEvent unknownAction =
        buttonEvent("ebank-confirm:maybe:discord-42:conf-123", "discord-42");

    listener.onButtonInteraction(foreign);
    listener.onButtonInteraction(malformed);
    listener.onButtonInteraction(unknownAction);

    verifyNoInteractions(agent);
    verify(foreign, never()).deferEdit();
    verify(malformed, never()).deferEdit();
    verify(unknownAction, never()).deferEdit();
  }

  @Test
  void handlesStatusErrorsConciselyAndTruncatesLongResponses() {
    MessageReceivedEvent conflictEvent = messageEvent("discord-42", false, "Autre message");
    MessageCreateAction conflictAction = mockChannelAction(conflictEvent);
    when(agent.chat("Autre message", "sub-42:discord:discord-42"))
        .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Internal detail stack"));

    listener.onMessageReceived(conflictEvent);

    ArgumentCaptor<String> errorCaptor = ArgumentCaptor.forClass(String.class);
    verify(conflictEvent.getChannel()).sendMessage(errorCaptor.capture());
    assertTrue(errorCaptor.getValue().contains("confirmation est déjà en attente"));
    verify(conflictAction).queue();

    MessageReceivedEvent longEvent = messageEvent("discord-43", false, "Rapport long");
    MessageCreateAction longAction = mockChannelAction(longEvent);
    when(agent.chat("Rapport long", "sub-43:discord:discord-43"))
        .thenReturn(
            new AgentChatResponse("sub-43:discord:discord-43", "a".repeat(2500), null, List.of()));

    listener.onMessageReceived(longEvent);

    ArgumentCaptor<String> longCaptor = ArgumentCaptor.forClass(String.class);
    verify(longEvent.getChannel()).sendMessage(longCaptor.capture());
    assertEquals(2000, longCaptor.getValue().length());
    assertTrue(longCaptor.getValue().endsWith("..."));
    verify(longAction).queue();
  }

  private static MessageReceivedEvent messageEvent(String userId, boolean bot, String content) {
    MessageReceivedEvent event = mock(MessageReceivedEvent.class);
    User author = mock(User.class);
    Message message = mock(Message.class);
    MessageChannelUnion channel = mock(MessageChannelUnion.class);
    when(event.getAuthor()).thenReturn(author);
    when(author.getId()).thenReturn(userId);
    when(author.isBot()).thenReturn(bot);
    when(event.getMessage()).thenReturn(message);
    when(message.getContentRaw()).thenReturn(content);
    when(event.getChannel()).thenReturn(channel);
    return event;
  }

  private static MessageCreateAction mockChannelAction(MessageReceivedEvent event) {
    MessageCreateAction action = mock(MessageCreateAction.class);
    when(event.getChannel().sendMessage(anyString())).thenReturn(action);
    when(action.setComponents(any(MessageTopLevelComponent[].class))).thenReturn(action);
    return action;
  }

  private static ButtonInteractionEvent buttonEvent(String componentId, String clickingUserId) {
    ButtonInteractionEvent event = mock(ButtonInteractionEvent.class);
    User user = mock(User.class);
    when(event.getComponentId()).thenReturn(componentId);
    when(event.getUser()).thenReturn(user);
    when(user.getId()).thenReturn(clickingUserId);
    return event;
  }

  @SuppressWarnings("unchecked")
  private static InteractionHook mockDeferredEdit(ButtonInteractionEvent event) {
    MessageEditCallbackAction callbackAction = mock(MessageEditCallbackAction.class);
    InteractionHook hook = mock(InteractionHook.class);
    when(event.deferEdit()).thenReturn(callbackAction);
    doAnswer(
            invocation -> {
              Consumer<InteractionHook> consumer = invocation.getArgument(0);
              consumer.accept(hook);
              return null;
            })
        .when(callbackAction)
        .queue(any(Consumer.class));
    return hook;
  }

  @SuppressWarnings("unchecked")
  private static WebhookMessageEditAction<Message> mockHookEdit(InteractionHook hook) {
    WebhookMessageEditAction<Message> editAction = mock(WebhookMessageEditAction.class);
    when(hook.editOriginal(anyString())).thenReturn(editAction);
    when(editAction.setComponents(any(Collection.class))).thenReturn(editAction);
    when(editAction.setComponents(any(MessageTopLevelComponent[].class))).thenReturn(editAction);
    return editAction;
  }
}
