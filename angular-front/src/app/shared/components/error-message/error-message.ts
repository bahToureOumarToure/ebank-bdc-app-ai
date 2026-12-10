import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { ApiError } from '../../../core/models/api-error.model';

@Component({
  selector: 'app-error-message',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (error(); as err) {
      <div class="error-box" role="alert">
        <div class="error-header">
          <strong>{{ err.title }}</strong>
          @if (err.status > 0) {
            <span class="badge badge-danger">HTTP {{ err.status }}</span>
          }
        </div>
        <p class="error-detail">{{ err.detail }}</p>
        @if (fieldErrors().length > 0) {
          <ul class="error-list">
            @for (entry of fieldErrors(); track entry.field) {
              <li>
                <span class="mono">{{ entry.field }}</span> : {{ entry.message }}
              </li>
            }
          </ul>
        }
      </div>
    }
  `,
  styles: `
    .error-box {
      border: 1px solid #fecaca;
      background: var(--accent-crimson-bg);
      color: #7f1d1d;
      border-radius: var(--radius-sm);
      padding: 0.9rem 1rem;
      margin-bottom: 1rem;
    }

    .error-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 0.5rem;
      margin-bottom: 0.3rem;
    }

    .error-detail {
      margin: 0;
      font-size: 0.9rem;
    }

    .error-list {
      margin: 0.5rem 0 0;
      padding-left: 1.1rem;
      font-size: 0.85rem;
    }
  `,
})
export class ErrorMessageComponent {
  readonly error = input<ApiError | null>(null);

  protected readonly fieldErrors = computed(() => {
    const errors = this.error()?.errors;
    if (!errors) {
      return [];
    }
    return Object.entries(errors).map(([field, message]) => ({ field, message }));
  });
}
