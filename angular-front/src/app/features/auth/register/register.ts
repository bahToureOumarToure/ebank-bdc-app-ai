import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { AuthService } from '../../../core/services/auth.service';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';

@Component({
  selector: 'app-register',
  imports: [RouterLink, ErrorMessageComponent],
  templateUrl: './register.html',
  styleUrl: './register.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RegisterComponent {
  private readonly authService = inject(AuthService);

  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected async startRegistration(): Promise<void> {
    this.busy.set(true);
    this.error.set(null);
    try {
      await this.authService.register();
    } catch (err) {
      this.error.set(toApiError(err));
      this.busy.set(false);
    }
  }
}
