import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { Account, AccountStatus } from '../../../core/models/account.model';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { MoneyPipe } from '../../../shared/pipes/money.pipe';
import { AccountsService } from '../accounts.service';

@Component({
  selector: 'app-account-list',
  imports: [RouterLink, MoneyPipe, ErrorMessageComponent],
  templateUrl: './account-list.html',
  styleUrl: './account-list.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AccountListComponent implements OnInit {
  private readonly accountsService = inject(AccountsService);

  protected readonly accounts = signal<Account[]>([]);
  protected readonly needsOnboarding = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly activeCount = computed(
    () => this.accounts().filter((account) => account.status === 'ACTIVATED').length,
  );
  protected readonly pendingCount = computed(
    () => this.accounts().filter((account) => account.status === 'PENDING').length,
  );

  ngOnInit(): void {
    this.loadAccounts();
  }

  protected loadAccounts(): void {
    this.error.set(null);
    this.needsOnboarding.set(false);
    this.accountsService.getMyAccounts().subscribe({
      next: (list) => this.accounts.set(list),
      error: (err) => {
        const apiError = toApiError(err);
        if (apiError.status === 404) {
          this.needsOnboarding.set(true);
          return;
        }
        this.error.set(apiError);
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
