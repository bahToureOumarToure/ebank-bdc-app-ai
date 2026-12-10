import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Account, AccountStatus, AccountType } from '../../../core/models/account.model';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { Customer } from '../../../core/models/customer.model';
import { NotificationService } from '../../../core/services/notification.service';
import {
  ConfirmDialogComponent,
  SummaryRow,
} from '../../../shared/components/confirm-dialog/confirm-dialog';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { AccountsService } from '../../accounts/accounts.service';
import { CustomersService } from '../../customers/customers.service';

interface PendingStatusTransition {
  account: Account;
  targetStatus: AccountStatus;
}

@Component({
  selector: 'app-admin-accounts',
  imports: [
    ReactiveFormsModule,
    DatePipe,
    MoneyPipe,
    ErrorMessageComponent,
    ConfirmDialogComponent,
  ],
  templateUrl: './admin-accounts.html',
  styleUrl: './admin-accounts.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminAccountsComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly accountsService = inject(AccountsService);
  private readonly customersService = inject(CustomersService);
  private readonly notifications = inject(NotificationService);

  protected readonly accounts = signal<Account[]>([]);
  protected readonly customers = signal<Customer[]>([]);
  protected readonly statusFilter = signal<AccountStatus | 'ALL'>('ALL');
  protected readonly submitting = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly pendingTransition = signal<PendingStatusTransition | null>(null);

  protected readonly form = this.fb.group({
    customerId: this.fb.control<number | null>(null, [Validators.required, Validators.min(1)]),
    accountType: this.fb.nonNullable.control<AccountType>('CURRENT_ACCOUNT', [Validators.required]),
    currency: this.fb.nonNullable.control<string>('MAD', [
      Validators.required,
      Validators.minLength(3),
      Validators.maxLength(3),
    ]),
    initialBalance: this.fb.nonNullable.control<number>(0, [
      Validators.required,
      Validators.min(0),
    ]),
  });

  protected readonly filteredAccounts = computed(() => {
    const filter = this.statusFilter();
    const list = this.accounts();
    return filter === 'ALL' ? list : list.filter((account) => account.status === filter);
  });

  protected readonly pendingCount = computed(
    () => this.accounts().filter((account) => account.status === 'PENDING').length,
  );

  protected readonly confirmSummary = computed<SummaryRow[]>(() => {
    const transition = this.pendingTransition();
    if (!transition) {
      return [];
    }
    return [
      { label: 'Compte', value: transition.account.id },
      {
        label: 'Titulaire',
        value: transition.account.customer?.name ?? `Client #${transition.account.customerId}`,
      },
      { label: 'Statut actuel', value: transition.account.status },
      { label: 'Nouveau statut', value: transition.targetStatus },
    ];
  });

  ngOnInit(): void {
    this.loadData();
  }

  protected loadData(): void {
    this.error.set(null);
    this.accountsService.getAllAccounts().subscribe({
      next: (list) => this.accounts.set(list),
      error: (err) => this.error.set(toApiError(err)),
    });

    this.customersService.getAllCustomers().subscribe({
      next: (list) => this.customers.set(list),
      error: () => this.customers.set([]),
    });
  }

  protected selectCustomerFromList(event: Event): void {
    const select = event.target as HTMLSelectElement;
    const parsed = Number(select.value);
    if (Number.isInteger(parsed) && parsed > 0) {
      this.form.controls.customerId.setValue(parsed);
      this.form.controls.customerId.markAsDirty();
    }
  }

  protected createAccount(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const customerId = Number(raw.customerId);
    this.submitting.set(true);
    this.error.set(null);

    this.accountsService
      .createAdminAccount({
        customerId,
        accountType: raw.accountType,
        currency: raw.currency.trim().toUpperCase(),
        initialBalance: Number(raw.initialBalance),
      })
      .subscribe({
        next: (created) => {
          this.submitting.set(false);
          this.accounts.update((current) => [created, ...current]);
          this.form.patchValue({ initialBalance: 0 });
          this.notifications.success(`Compte ${created.id} créé (${created.status}).`);
        },
        error: (err) => {
          this.submitting.set(false);
          this.error.set(toApiError(err));
        },
      });
  }

  protected askTransition(account: Account, targetStatus: AccountStatus): void {
    this.pendingTransition.set({ account, targetStatus });
  }

  protected confirmStatusUpdate(): void {
    const transition = this.pendingTransition();
    this.pendingTransition.set(null);
    if (!transition) {
      return;
    }

    this.error.set(null);
    this.accountsService
      .updateAccountStatus(transition.account.id, { status: transition.targetStatus })
      .subscribe({
        next: (updated) => {
          this.accounts.update((list) =>
            list.map((item) => (item.id === updated.id ? updated : item)),
          );
          this.notifications.success(
            `Statut du compte ${updated.id} mis à jour : ${updated.status}.`,
          );
        },
        error: (err) => this.error.set(toApiError(err)),
      });
  }

  protected badgeClass(status: AccountStatus): string {
    switch (status) {
      case 'ACTIVATED':
        return 'badge badge-active';
      case 'PENDING':
        return 'badge badge-pending';
      case 'SUSPENDED':
      case 'BLOCKED':
        return 'badge badge-danger';
      default:
        return 'badge badge-neutral';
    }
  }
}
