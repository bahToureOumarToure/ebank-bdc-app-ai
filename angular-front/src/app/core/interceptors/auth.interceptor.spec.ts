import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../environments/environment';
import { AuthService } from '../services/auth.service';
import { authInterceptor } from './auth.interceptor';

function makeToken(sub: string): string {
  const encode = (obj: object) =>
    btoa(JSON.stringify(obj)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  return `${encode({ alg: 'none', typ: 'JWT' })}.${encode({
    sub,
    exp: Math.floor(Date.now() / 1000) + 600,
  })}.sig`;
}

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let authService: AuthService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    authService = TestBed.inject(AuthService);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('adds Bearer Authorization header for gateway requests when authenticated', () => {
    const token = makeToken('user-1');
    authService.setSessionFromToken(token);

    http.get(`${environment.apiUrl}/api/accounts/me`).subscribe();

    const req = httpMock.expectOne(`${environment.apiUrl}/api/accounts/me`);
    expect(req.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    req.flush([]);
  });

  it('does not attach Authorization header for non-gateway URLs such as Keycloak token endpoint', () => {
    const token = makeToken('user-1');
    authService.setSessionFromToken(token);

    http.post(`${environment.keycloak.issuerUrl}/protocol/openid-connect/token`, '').subscribe();

    const req = httpMock.expectOne(
      `${environment.keycloak.issuerUrl}/protocol/openid-connect/token`,
    );
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });
});
