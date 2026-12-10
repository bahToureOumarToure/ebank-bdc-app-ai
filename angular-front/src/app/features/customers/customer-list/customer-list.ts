import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { Customer } from '../../../core/models/customer.model';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { CustomerFormComponent } from '../customer-form/customer-form';
import { CustomersService } from '../customers.service';

@Component({
  selector: 'app-customer-list',
  imports: [CustomerFormComponent, ErrorMessageComponent],
  templateUrl: './customer-list.html',
  styleUrl: './customer-list.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CustomerListComponent implements OnInit {
  private readonly customersService = inject(CustomersService);

  protected readonly customers = signal<Customer[]>([]);
  protected readonly error = signal<ApiError | null>(null);

  ngOnInit(): void {
    this.loadCustomers();
  }

  protected loadCustomers(): void {
    this.error.set(null);
    this.customersService.getAllCustomers().subscribe({
      next: (list) => this.customers.set(list),
      error: (err) => this.error.set(toApiError(err)),
    });
  }

  protected onCustomerCreated(created: Customer): void {
    this.customers.update((current) => [created, ...current]);
  }
}
