import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Account } from '../../../core/models/account.model';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { NotificationService } from '../../../core/services/notification.service';
import {
  ConfirmDialogComponent,
  SummaryRow,
} from '../../../shared/components/confirm-dialog/confirm-dialog';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { AccountsService } from '../accounts.service';

export type BankOperationKind = 'CREDIT' | 'DEBIT' | 'TRANSFER';

@Component({
  selector: 'app-account-operation',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MoneyPipe,
    ErrorMessageComponent,
    ConfirmDialogComponent,
  ],
  templateUrl: './account-operation.html',
  styleUrl: './account-operation.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AccountOperationComponent {
  private readonly fb = inject(FormBuilder);
  private readonly accountsService = inject(AccountsService);
  private readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly id = input.required<string>();

  protected readonly account = signal<Account | null>(null);
  protected readonly otherAccounts = signal<Account[]>([]);
  protected readonly submitting = signal(false);
  protected readonly confirmOpen = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly selectedType = signal<BankOperationKind>('CREDIT');

  protected readonly form = this.fb.group({
    operationType: this.fb.nonNullable.control<BankOperationKind>('CREDIT', [Validators.required]),
    amount: this.fb.control<number | null>(null, [Validators.required, Validators.min(0.01)]),
    destinationAccountId: this.fb.nonNullable.control<string>(''),
  });

  protected readonly confirmSummary = computed<SummaryRow[]>(() => {
    const current = this.account();
    const currency = current?.currency ?? 'MAD';
    const raw = this.form.getRawValue();
    const amount = Number(raw.amount ?? 0).toFixed(2);
    const rows: SummaryRow[] = [
      { label: 'Opération', value: this.labelForType(raw.operationType) },
      { label: 'Compte source', value: this.id() },
      { label: 'Montant', value: `${amount} ${currency}` },
    ];
    if (raw.operationType === 'TRANSFER') {
      rows.push({
        label: 'Compte destinataire',
        value: raw.destinationAccountId.trim(),
      });
    }
    return rows;
  });

  constructor() {
    this.form.controls.operationType.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((type) => {
        this.selectedType.set(type);
        this.updateDestinationValidators(type);
      });

    effect(() => {
      const accountId = this.id();
      if (accountId) {
        this.loadContext(accountId);
      }
    });
  }

  protected requestConfirmation(): void {
    this.error.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.confirmOpen.set(true);
  }

  protected executeOperation(): void {
    this.confirmOpen.set(false);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const accountId = this.id();
    const raw = this.form.getRawValue();
    const amount = Number(raw.amount);
    this.submitting.set(true);
    this.error.set(null);

    if (raw.operationType === 'CREDIT') {
      this.accountsService.creditMyAccount(accountId, { amount }).subscribe({
        next: () => this.onSuccess(accountId, 'Crédit exécuté avec succès.'),
        error: (err) => this.onError(err),
      });
      return;
    }

    if (raw.operationType === 'DEBIT') {
      this.accountsService.debitMyAccount(accountId, { amount }).subscribe({
        next: () => this.onSuccess(accountId, 'Débit exécuté avec succès.'),
        error: (err) => this.onError(err),
      });
      return;
    }

    this.accountsService
      .transferFromMyAccount(accountId, {
        destinationAccountId: raw.destinationAccountId.trim(),
        amount,
      })
      .subscribe({
        next: () => this.onSuccess(accountId, 'Virement exécuté avec succès.'),
        error: (err) => this.onError(err),
      });
  }

  protected pickDestination(accountId: string): void {
    this.form.controls.destinationAccountId.setValue(accountId);
    this.form.controls.destinationAccountId.markAsDirty();
  }

  private loadContext(accountId: string): void {
    this.error.set(null);
    this.accountsService.getMyAccountById(accountId).subscribe({
      next: (acc) => this.account.set(acc),
      error: (err) => this.error.set(toApiError(err)),
    });

    this.accountsService.getMyAccounts().subscribe({
      next: (list) =>
        this.otherAccounts.set(
          list.filter((item) => item.id !== accountId && item.status === 'ACTIVATED'),
        ),
      error: () => this.otherAccounts.set([]),
    });
  }

  private updateDestinationValidators(type: BankOperationKind): void {
    const dest = this.form.controls.destinationAccountId;
    if (type === 'TRANSFER') {
      dest.setValidators([Validators.required, Validators.pattern(/^\S+$/)]);
    } else {
      dest.clearValidators();
    }
    dest.updateValueAndValidity();
  }

  private onSuccess(accountId: string, message: string): void {
    this.submitting.set(false);
    this.notifications.success(message);
    void this.router.navigate(['/accounts', accountId]);
  }

  private onError(err: unknown): void {
    this.submitting.set(false);
    this.error.set(toApiError(err));
  }

  private labelForType(type: BankOperationKind): string {
    switch (type) {
      case 'CREDIT':
        return 'Crédit';
      case 'DEBIT':
        return 'Débit';
      case 'TRANSFER':
        return 'Virement';
    }
  }
}
