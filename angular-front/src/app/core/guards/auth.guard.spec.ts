import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  provideRouter,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { AuthService } from '../services/auth.service';
import { authGuard } from './auth.guard';

function makeToken(sub: string): string {
  const encode = (obj: object) =>
    btoa(JSON.stringify(obj)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  return `${encode({ alg: 'none', typ: 'JWT' })}.${encode({
    sub,
    exp: Math.floor(Date.now() / 1000) + 600,
  })}.sig`;
}

describe('authGuard', () => {
  let authService: AuthService;
  const dummyRoute = {} as ActivatedRouteSnapshot;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([])],
    });
    authService = TestBed.inject(AuthService);
  });

  it('allows activation when authenticated', () => {
    authService.setSessionFromToken(makeToken('user-1'));
    const result = TestBed.runInInjectionContext(() =>
      authGuard(dummyRoute, { url: '/accounts' } as RouterStateSnapshot),
    );
    expect(result).toBe(true);
  });

  it('redirects to /login with returnUrl when unauthenticated', () => {
    const result = TestBed.runInInjectionContext(() =>
      authGuard(dummyRoute, { url: '/accounts/open' } as RouterStateSnapshot),
    );
    expect(result).toBeInstanceOf(UrlTree);
    expect((result as UrlTree).toString()).toBe('/login?returnUrl=%2Faccounts%2Fopen');
  });
});
