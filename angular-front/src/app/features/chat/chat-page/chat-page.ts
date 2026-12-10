import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { ChatMessage, DiscordLinkCodeResponse } from '../../../core/models/chat.model';
import { NotificationService } from '../../../core/services/notification.service';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { ChatService } from '../chat.service';

@Component({
  selector: 'app-chat-page',
  imports: [ReactiveFormsModule, DatePipe, ErrorMessageComponent],
  templateUrl: './chat-page.html',
  styleUrl: './chat-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ChatPageComponent {
  private readonly fb = inject(FormBuilder);
  private readonly chatService = inject(ChatService);
  private readonly notifications = inject(NotificationService);

  protected readonly quickPrompts = [
    'Quel est le solde de mes comptes ?',
    'Liste mes dernières transactions',
    'Quels sont mes comptes actifs ?',
  ];

  protected readonly messages = signal<ChatMessage[]>([]);
  protected readonly conversationId = signal<string | undefined>(undefined);
  protected readonly sending = signal(false);
  protected readonly confirmingId = signal<string | null>(null);
  protected readonly resolvedConfirmations = signal<Record<string, 'approved' | 'rejected'>>({});
  protected readonly discordLink = signal<DiscordLinkCodeResponse | null>(null);
  protected readonly generatingLink = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    query: ['', [Validators.required, Validators.maxLength(4000)]],
  });

  protected usePrompt(prompt: string): void {
    this.form.controls.query.setValue(prompt);
    this.sendMessage();
  }

  protected sendMessage(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const query = this.form.controls.query.value.trim();
    if (!query) {
      return;
    }

    this.error.set(null);
    this.sending.set(true);
    this.messages.update((list) => [
      ...list,
      {
        id: crypto.randomUUID(),
        sender: 'user',
        text: query,
        timestamp: new Date().toISOString(),
      },
    ]);
    this.form.reset({ query: '' });

    this.chatService.chat(query, this.conversationId()).subscribe({
      next: (response) => {
        this.sending.set(false);
        this.conversationId.set(response.conversationId);
        this.messages.update((list) => [
          ...list,
          {
            id: crypto.randomUUID(),
            sender: 'assistant',
            text: response.answer,
            timestamp: new Date().toISOString(),
            confirmationId: response.confirmationId,
            pendingToolCalls: response.pendingToolCalls,
          },
        ]);
      },
      error: (err) => {
        this.sending.set(false);
        this.error.set(toApiError(err));
      },
    });
  }

  protected resolveConfirmation(confirmationId: string, approved: boolean): void {
    const convId = this.conversationId();
    if (!convId || this.confirmingId() !== null) {
      return;
    }

    this.error.set(null);
    this.confirmingId.set(confirmationId);
    this.chatService
      .confirm({
        conversationId: convId,
        confirmationId,
        approved,
      })
      .subscribe({
        next: (response) => {
          this.confirmingId.set(null);
          this.resolvedConfirmations.update((map) => ({
            ...map,
            [confirmationId]: approved ? 'approved' : 'rejected',
          }));
          this.messages.update((list) => [
            ...list,
            {
              id: crypto.randomUUID(),
              sender: 'assistant',
              text: response.answer,
              timestamp: new Date().toISOString(),
              confirmationId: response.confirmationId,
              pendingToolCalls: response.pendingToolCalls,
            },
          ]);
        },
        error: (err) => {
          this.confirmingId.set(null);
          this.error.set(toApiError(err));
        },
      });
  }

  protected confirmationDecision(confirmationId: string): 'approved' | 'rejected' | undefined {
    return this.resolvedConfirmations()[confirmationId];
  }

  protected generateDiscordCode(): void {
    this.error.set(null);
    this.generatingLink.set(true);
    this.chatService.generateDiscordLinkCode().subscribe({
      next: (response) => {
        this.generatingLink.set(false);
        this.discordLink.set(response);
        this.notifications.info('Code de liaison Discord généré.');
      },
      error: (err) => {
        this.generatingLink.set(false);
        this.error.set(toApiError(err));
      },
    });
  }

  protected async copyDiscordCommand(code: string): Promise<void> {
    const command = `!link ${code}`;
    try {
      await navigator.clipboard.writeText(command);
      this.notifications.success(`Commande « ${command} » copiée dans le presse-papiers.`);
    } catch {
      this.notifications.info(`Copiez manuellement la commande : ${command}`);
    }
  }
}
