import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../../../core/models/api-error.model';
import { AuthService } from '../../../core/services/auth.service';
import { ErrorMessageComponent } from '../../../shared/components/error-message/error-message';
import { CustomersService } from '../../customers/customers.service';

@Component({
  selector: 'app-auth-callback',
  imports: [RouterLink, ErrorMessageComponent],
  templateUrl: './callback.html',
  styleUrl: './callback.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AuthCallbackComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly authService = inject(AuthService);
  private readonly customersService = inject(CustomersService);

  protected readonly statusText = signal('Validation de la session Keycloak en cours…');
  protected readonly error = signal<ApiError | null>(null);

  async ngOnInit(): Promise<void> {
    const query = this.route.snapshot.queryParamMap;
    const oauthError = query.get('error');
    if (oauthError) {
      this.error.set({
        title: 'Authentification annulée',
        status: 401,
        detail: query.get('error_description') ?? `Réponse Keycloak : ${oauthError}`,
      });
      return;
    }

    const code = query.get('code') ?? '';
    const state = query.get('state') ?? '';
    try {
      const returnUrl = await this.authService.handleCallback(code, state);
      this.statusText.set('Vérification de votre profil client…');
      await this.resolveDestination(returnUrl);
    } catch (err) {
      this.error.set(toApiError(err));
    }
  }

  private async resolveDestination(returnUrl: string): Promise<void> {
    try {
      await firstValueFrom(this.customersService.getMyProfile());
      await this.router.navigateByUrl(returnUrl);
    } catch (err) {
      const apiError = toApiError(err);
      if (apiError.status === 404) {
        await this.router.navigate(['/onboarding']);
        return;
      }
      await this.router.navigateByUrl(returnUrl);
    }
  }
}
