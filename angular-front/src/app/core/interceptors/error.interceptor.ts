import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { toApiError } from '../models/api-error.model';
import { AuthService } from '../services/auth.service';
import { NotificationService } from '../services/notification.service';

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const router = inject(Router);
  const authService = inject(AuthService);
  const notifications = inject(NotificationService);

  return next(req).pipe(
    catchError((error) => {
      const apiError = toApiError(error);

      if (apiError.status === 401) {
        authService.clearSession();
        notifications.error(apiError.detail);
        const currentUrl = router.url;
        if (!currentUrl.startsWith('/login') && !currentUrl.startsWith('/auth/callback')) {
          void router.navigate(['/login'], { queryParams: { returnUrl: currentUrl } });
        }
      } else if (apiError.status === 403) {
        notifications.error("Accès refusé : vous n'avez pas les droits requis.");
      } else if (apiError.status === 0 || apiError.status >= 500) {
        notifications.error(apiError.detail);
      }

      return throwError(() => apiError);
    }),
  );
};
