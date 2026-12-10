import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

export interface SummaryRow {
  label: string;
  value: string;
}

@Component({
  selector: 'app-confirm-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (open()) {
      <div class="dialog-backdrop" role="presentation" (click)="cancelled.emit()">
        <div
          class="dialog-panel"
          role="dialog"
          aria-modal="true"
          [attr.aria-label]="title()"
          (click)="$event.stopPropagation()"
        >
          <h2 class="dialog-title">{{ title() }}</h2>
          <p class="dialog-message">{{ message() }}</p>
          @if (summaryItems().length > 0) {
            <dl class="summary-grid">
              @for (item of summaryItems(); track item.label) {
                <div class="summary-row">
                  <dt>{{ item.label }}</dt>
                  <dd class="mono">{{ item.value }}</dd>
                </div>
              }
            </dl>
          }
          <div class="dialog-actions">
            <button type="button" class="btn btn-secondary" (click)="cancelled.emit()">
              Annuler
            </button>
            <button
              type="button"
              [class]="danger() ? 'btn btn-danger' : 'btn btn-primary'"
              (click)="confirmed.emit()"
            >
              {{ confirmLabel() }}
            </button>
          </div>
        </div>
      </div>
    }
  `,
  styles: `
    .dialog-backdrop {
      position: fixed;
      inset: 0;
      z-index: 1300;
      background: rgba(15, 41, 66, 0.55);
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 1rem;
    }

    .dialog-panel {
      width: 100%;
      max-width: 460px;
      background: var(--bg-surface);
      border: 1px solid var(--border-color);
      border-radius: var(--radius-md);
      box-shadow: var(--shadow-md);
      padding: 1.5rem;
    }

    .dialog-title {
      margin: 0 0 0.5rem;
      font-size: 1.15rem;
    }

    .dialog-message {
      margin: 0 0 1rem;
      color: var(--text-secondary);
      font-size: 0.92rem;
    }

    .summary-grid {
      margin: 0 0 1.25rem;
      background: var(--bg-subtle);
      border-radius: var(--radius-sm);
      padding: 0.8rem 1rem;
      display: grid;
      gap: 0.45rem;
    }

    .summary-row {
      display: flex;
      justify-content: space-between;
      gap: 0.75rem;
      font-size: 0.88rem;
    }

    .summary-row dt {
      color: var(--text-secondary);
    }

    .summary-row dd {
      margin: 0;
      font-weight: 600;
      text-align: right;
    }

    .dialog-actions {
      display: flex;
      justify-content: flex-end;
      gap: 0.65rem;
    }
  `,
})
export class ConfirmDialogComponent {
  readonly open = input(false);
  readonly title = input('Confirmer l’opération');
  readonly message = input('Veuillez vérifier les détails avant de valider.');
  readonly summaryItems = input<SummaryRow[]>([]);
  readonly confirmLabel = input('Confirmer');
  readonly danger = input(false);

  readonly confirmed = output<void>();
  readonly cancelled = output<void>();
}
