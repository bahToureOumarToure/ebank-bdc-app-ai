import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { environment } from '../../../environments/environment';
import { AuthService, OIDC_NAVIGATOR, sanitizeReturnUrl } from './auth.service';

function makeUnsignedJwt(payload: Record<string, unknown>): string {
  const header = toBase64Url(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = toBase64Url(JSON.stringify(payload));
  return `${header}.${body}.sig`;
}

function toBase64Url(raw: string): string {
  return btoa(raw).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;
  let router: Router;
  const navigateSpy = vi.fn<(url: string) => void>();

  beforeEach(() => {
    sessionStorage.clear();
    navigateSpy.mockReset();

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: OIDC_NAVIGATOR, useValue: navigateSpy },
      ],
    });

    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    httpMock.verify();
    sessionStorage.clear();
  });

  it('builds PKCE authorization URL and delegates external navigation on login', async () => {
    await service.login('/accounts/open');

    expect(navigateSpy).toHaveBeenCalledTimes(1);
    const redirectedUrl = new URL(navigateSpy.mock.calls[0][0]);
    expect(redirectedUrl.origin + redirectedUrl.pathname).toBe(
      `${environment.keycloak.issuerUrl}/protocol/openid-connect/auth`,
    );
    expect(redirectedUrl.searchParams.get('client_id')).toBe(environment.keycloak.clientId);
    expect(redirectedUrl.searchParams.get('response_type')).toBe('code');
    expect(redirectedUrl.searchParams.get('code_challenge_method')).toBe('S256');
    expect(redirectedUrl.searchParams.get('code_challenge')).toBeTruthy();
    expect(sessionStorage.getItem('ebank_oidc_state')).toBe(
      redirectedUrl.searchParams.get('state'),
    );
    expect(sessionStorage.getItem('ebank_oidc_return')).toBe('/accounts/open');
  });

  it('builds registrations URL on register', async () => {
    await service.register();

    expect(navigateSpy).toHaveBeenCalledTimes(1);
    const url = new URL(navigateSpy.mock.calls[0][0]);
    expect(url.pathname).toContain('/protocol/openid-connect/registrations');
    expect(sessionStorage.getItem('ebank_oidc_return')).toBe('/onboarding');
  });

  it('exchanges authorization code for JWT session in memory and extracts roles', async () => {
    const url = new URL(await service.buildAuthorizationUrl('login', '/chat'));
    const state = url.searchParams.get('state')!;
    const futureExp = Math.floor(Date.now() / 1000) + 600;
    const accessToken = makeUnsignedJwt({
      sub: 'kc-user-42',
      preferred_username: 'salma',
      name: 'Salma Bennani',
      email: 'salma@ebank.local',
      exp: futureExp,
      realm_access: { roles: ['USER', 'admin', 'offline_access'] },
    });

    const callbackPromise = service.handleCallback('auth-code-123', state);

    const req = httpMock.expectOne(
      `${environment.keycloak.issuerUrl}/protocol/openid-connect/token`,
    );
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toContain('grant_type=authorization_code');
    expect(req.request.body).toContain('code=auth-code-123');
    req.flush({
      access_token: accessToken,
      id_token: 'id-token-xyz',
      token_type: 'Bearer',
      expires_in: 600,
    });

    const returnUrl = await callbackPromise;
    expect(returnUrl).toBe('/chat');
    expect(service.isAuthenticated()).toBe(true);
    expect(service.isAdmin()).toBe(true);
    expect(service.hasRole('USER')).toBe(true);
    expect(service.user()?.username).toBe('salma');
    expect(service.accessToken()).toBe(accessToken);
    expect(sessionStorage.getItem('ebank_oidc_state')).toBeNull();
  });

  it('rejects callback with mismatched state', async () => {
    await service.buildAuthorizationUrl('login', '/accounts');

    await expect(service.handleCallback('code-1', 'wrong-state')).rejects.toThrow(
      /État OIDC invalide/,
    );
    expect(service.isAuthenticated()).toBe(false);
  });

  it('redirects to Keycloak logout when idToken is present, else navigates to /login', () => {
    const futureExp = Math.floor(Date.now() / 1000) + 300;
    const tokenWithId = makeUnsignedJwt({ sub: 'u1', exp: futureExp });
    service.setSessionFromToken(tokenWithId, 'my-id-token');

    service.logout();
    expect(service.isAuthenticated()).toBe(false);
    expect(navigateSpy).toHaveBeenCalledTimes(1);
    expect(navigateSpy.mock.calls[0][0]).toContain('/protocol/openid-connect/logout');
    expect(navigateSpy.mock.calls[0][0]).toContain('id_token_hint=my-id-token');

    const routerSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    service.setSessionFromToken(tokenWithId);
    service.logout();
    expect(routerSpy).toHaveBeenCalledWith(['/login']);
  });

  it('sanitizes external or protocol-relative return URLs', () => {
    expect(sanitizeReturnUrl('/accounts/123')).toBe('/accounts/123');
    expect(sanitizeReturnUrl('https://evil.example')).toBe('/accounts');
    expect(sanitizeReturnUrl('//evil.example')).toBe('/accounts');
    expect(sanitizeReturnUrl('/\\evil')).toBe('/accounts');
    expect(sanitizeReturnUrl(null)).toBe('/accounts');
  });
});
