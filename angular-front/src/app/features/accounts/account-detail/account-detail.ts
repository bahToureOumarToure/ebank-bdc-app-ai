import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Account, AccountStatus, AccountTransaction } from '../../../core/models/account.model';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { AccountsService } from '../accounts.service';

@Component({
  selector: 'app-account-detail',
  imports: [RouterLink, DatePipe, MoneyPipe, ErrorMessageComponent],
  templateUrl: './account-detail.html',
  styleUrl: './account-detail.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AccountDetailComponent {
  private readonly accountsService = inject(AccountsService);

  readonly id = input.required<string>();

  protected readonly account = signal<Account | null>(null);
  protected readonly transactions = signal<AccountTransaction[]>([]);
  protected readonly error = signal<ApiError | null>(null);

  constructor() {
    effect(() => {
      const accountId = this.id();
      if (accountId) {
        this.loadDetails(accountId);
      }
    });
  }

  protected refresh(): void {
    const accountId = this.id();
    if (accountId) {
      this.loadDetails(accountId);
    }
  }

  private loadDetails(accountId: string): void {
    this.error.set(null);
    forkJoin({
      account: this.accountsService.getMyAccountById(accountId),
      transactions: this.accountsService.getMyAccountTransactions(accountId),
    }).subscribe({
      next: ({ account, transactions }) => {
        this.account.set(account);
        this.transactions.set(transactions);
      },
      error: (err) => {
        this.account.set(null);
        this.transactions.set([]);
        this.error.set(toApiError(err));
      },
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
