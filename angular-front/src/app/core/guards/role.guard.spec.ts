import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  provideRouter,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { AuthService } from '../services/auth.service';
import { roleGuard } from './role.guard';

function makeToken(roles: string[]): string {
  const encode = (obj: object) =>
    btoa(JSON.stringify(obj)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  return `${encode({ alg: 'none', typ: 'JWT' })}.${encode({
    sub: 'user-1',
    exp: Math.floor(Date.now() / 1000) + 600,
    realm_access: { roles },
  })}.sig`;
}

describe('roleGuard', () => {
  let authService: AuthService;
  const dummyRoute = {} as ActivatedRouteSnapshot;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([])],
    });
    authService = TestBed.inject(AuthService);
  });

  it('allows user holding ADMIN role', () => {
    authService.setSessionFromToken(makeToken(['USER', 'ADMIN']));
    const guard = roleGuard('ADMIN');
    const result = TestBed.runInInjectionContext(() =>
      guard(dummyRoute, { url: '/admin/accounts' } as RouterStateSnapshot),
    );
    expect(result).toBe(true);
  });

  it('redirects USER without ADMIN role back to /accounts', () => {
    authService.setSessionFromToken(makeToken(['USER']));
    const guard = roleGuard('ADMIN');
    const result = TestBed.runInInjectionContext(() =>
      guard(dummyRoute, { url: '/admin/accounts' } as RouterStateSnapshot),
    );
    expect(result).toBeInstanceOf(UrlTree);
    expect((result as UrlTree).toString()).toBe('/accounts');
  });

  it('redirects unauthenticated requests to /login', () => {
    const guard = roleGuard('ADMIN');
    const result = TestBed.runInInjectionContext(() =>
      guard(dummyRoute, { url: '/admin/customers' } as RouterStateSnapshot),
    );
    expect(result).toBeInstanceOf(UrlTree);
    expect((result as UrlTree).toString()).toBe('/login?returnUrl=%2Fadmin%2Fcustomers');
  });
});
