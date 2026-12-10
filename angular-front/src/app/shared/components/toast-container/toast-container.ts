import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { NotificationService } from '../../../core/services/notification.service';

@Component({
  selector: 'app-toast-container',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (notifications.notifications().length > 0) {
      <section class="toast-stack" aria-live="polite" aria-label="Notifications">
        @for (toast of notifications.notifications(); track toast.id) {
          <div class="toast-item" [attr.data-kind]="toast.kind" role="status">
            <span>{{ toast.message }}</span>
            <button
              type="button"
              class="toast-close"
              aria-label="Fermer la notification"
              (click)="notifications.dismiss(toast.id)"
            >
              ×
            </button>
          </div>
        }
      </section>
    }
  `,
  styles: `
    .toast-stack {
      position: fixed;
      right: 1rem;
      bottom: 1rem;
      z-index: 1250;
      display: flex;
      flex-direction: column;
      gap: 0.55rem;
      max-width: 360px;
      width: calc(100% - 2rem);
    }

    .toast-item {
      display: flex;
      align-items: flex-start;
      justify-content: space-between;
      gap: 0.75rem;
      padding: 0.8rem 0.95rem;
      border-radius: var(--radius-sm);
      box-shadow: var(--shadow-md);
      font-size: 0.88rem;
      border: 1px solid var(--border-color);
      background: var(--bg-surface);
    }

    .toast-item[data-kind='success'] {
      border-color: #6ee7b7;
      background: var(--accent-emerald-bg);
      color: #065f46;
    }

    .toast-item[data-kind='error'] {
      border-color: #fca5a5;
      background: var(--accent-crimson-bg);
      color: #7f1d1d;
    }

    .toast-close {
      border: none;
      background: transparent;
      font-size: 1.1rem;
      line-height: 1;
      cursor: pointer;
      color: inherit;
    }
  `,
})
export class ToastContainerComponent {
  protected readonly notifications = inject(NotificationService);
}
