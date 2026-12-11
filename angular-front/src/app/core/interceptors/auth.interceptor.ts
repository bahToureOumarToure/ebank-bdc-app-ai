import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { getRuntimeConfig } from '../config/runtime-config';
import { AuthService } from '../services/auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(getRuntimeConfig().apiUrl)) {
    return next(req);
  }
  const token = inject(AuthService).accessToken();
  if (!token) {
    return next(req);
  }
  return next(
    req.clone({
      setHeaders: {
        Authorization: `Bearer ${token}`,
      },
    }),
  );
};
