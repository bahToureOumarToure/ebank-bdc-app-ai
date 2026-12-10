import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { ApiError } from '../models/api-error.model';
import { AuthService } from '../services/auth.service';
import { NotificationService } from '../services/notification.service';
import { errorInterceptor } from './error.interceptor';

describe('errorInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let authService: AuthService;
  let notifications: NotificationService;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    authService = TestBed.inject(AuthService);
    notifications = TestBed.inject(NotificationService);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('clears session and redirects to /login on HTTP 401', () => {
    const clearSpy = vi.spyOn(authService, 'clearSession');
    const navSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    let capturedError: ApiError | undefined;

    http.get('/api/accounts/me').subscribe({
      error: (err: ApiError) => {
        capturedError = err;
      },
    });

    const req = httpMock.expectOne('/api/accounts/me');
    req.flush(
      { title: 'Non autorisé', status: 401, detail: 'Jeton expiré' },
      { status: 401, statusText: 'Unauthorized' },
    );

    expect(clearSpy).toHaveBeenCalledTimes(1);
    expect(navSpy).toHaveBeenCalledWith(['/login'], { queryParams: { returnUrl: '/' } });
    expect(capturedError?.status).toBe(401);
    expect(capturedError?.detail).toBe('Jeton expiré');
    expect(notifications.notifications().some((n) => n.kind === 'error')).toBe(true);
  });

  it('shows access denied notification on HTTP 403 and preserves ProblemDetail on 422', () => {
    let error403: ApiError | undefined;
    http.get('/api/customers').subscribe({
      error: (err: ApiError) => {
        error403 = err;
      },
    });
    httpMock
      .expectOne('/api/customers')
      .flush(
        { title: 'Forbidden', status: 403, detail: 'Forbidden' },
        { status: 403, statusText: 'Forbidden' },
      );

    expect(error403?.status).toBe(403);
    expect(notifications.notifications().some((n) => n.message.includes('Accès refusé'))).toBe(
      true,
    );

    let error422: ApiError | undefined;
    http.post('/api/accounts/me/1/debit', { amount: 9999 }).subscribe({
      error: (err: ApiError) => {
        error422 = err;
      },
    });
    httpMock.expectOne('/api/accounts/me/1/debit').flush(
      {
        title: 'Solde insuffisant',
        status: 422,
        detail: 'Le solde disponible est insuffisant.',
      },
      { status: 422, statusText: 'Unprocessable Entity' },
    );
    expect(error422?.status).toBe(422);
    expect(error422?.title).toBe('Solde insuffisant');
  });
});
