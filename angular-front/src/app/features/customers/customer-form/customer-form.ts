import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { Customer } from '../../../core/models/customer.model';
import { NotificationService } from '../../../core/services/notification.service';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { CustomersService } from '../customers.service';

@Component({
  selector: 'app-customer-form',
  imports: [ReactiveFormsModule, ErrorMessageComponent],
  templateUrl: './customer-form.html',
  styleUrl: './customer-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CustomerFormComponent {
  private readonly fb = inject(FormBuilder);
  private readonly customersService = inject(CustomersService);
  private readonly notifications = inject(NotificationService);

  readonly created = output<Customer>();

  protected readonly submitting = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(160)]],
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.error.set(null);
    const raw = this.form.getRawValue();
    this.customersService
      .createCustomer({
        name: raw.name.trim(),
        email: raw.email.trim(),
      })
      .subscribe({
        next: (customer) => {
          this.submitting.set(false);
          this.form.reset({ name: '', email: '' });
          this.notifications.success(`Client « ${customer.name} » créé (#${customer.id}).`);
          this.created.emit(customer);
        },
        error: (err) => {
          this.submitting.set(false);
          this.error.set(toApiError(err));
        },
      });
  }
}
