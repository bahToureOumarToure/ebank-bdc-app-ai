import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AccountType } from '../../../core/models/account.model';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { NotificationService } from '../../../core/services/notification.service';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { AccountsService } from '../accounts.service';

@Component({
  selector: 'app-open-account',
  imports: [ReactiveFormsModule, RouterLink, ErrorMessageComponent],
  templateUrl: './open-account.html',
  styleUrl: './open-account.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class OpenAccountComponent {
  private readonly fb = inject(FormBuilder);
  private readonly accountsService = inject(AccountsService);
  private readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);

  protected readonly submitting = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    accountType: ['CURRENT_ACCOUNT' as AccountType, [Validators.required]],
    currency: ['MAD', [Validators.required, Validators.minLength(3), Validators.maxLength(3)]],
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.error.set(null);
    const value = this.form.getRawValue();
    this.accountsService
      .openMyAccount({
        accountType: value.accountType,
        currency: value.currency.trim().toUpperCase(),
      })
      .subscribe({
        next: (created) => {
          this.submitting.set(false);
          this.notifications.success(
            `Demande d'ouverture créée (${created.status}) — solde initial 0,00 ${created.currency}.`,
          );
          void this.router.navigate(['/accounts']);
        },
        error: (err) => {
          this.submitting.set(false);
          this.error.set(toApiError(err));
        },
      });
  }
}
