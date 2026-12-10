import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { CustomersService } from '../../customers/customers.service';

@Component({
  selector: 'app-onboarding',
  imports: [ReactiveFormsModule, ErrorMessageComponent],
  templateUrl: './onboarding.html',
  styleUrl: './onboarding.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class OnboardingComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly customersService = inject(CustomersService);
  private readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);

  protected readonly submitting = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    phone: ['', [Validators.maxLength(32)]],
  });

  ngOnInit(): void {
    const user = this.authService.user();
    if (user) {
      this.form.patchValue({
        name: user.name || user.username,
        email: user.email,
      });
    }
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.error.set(null);
    const { name, email, phone } = this.form.getRawValue();
    this.customersService
      .onboardMe({
        name: name.trim(),
        email: email.trim(),
        phone: phone.trim() || undefined,
      })
      .subscribe({
        next: () => {
          this.submitting.set(false);
          this.notifications.success('Profil client enregistré avec succès.');
          void this.router.navigate(['/accounts']);
        },
        error: (err) => {
          this.submitting.set(false);
          this.error.set(toApiError(err));
        },
      });
  }
}
