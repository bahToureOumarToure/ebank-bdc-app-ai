import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/services/auth.service';

function makeToken(roles: string[]): string {
  const encode = (obj: object) =>
    btoa(JSON.stringify(obj)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  return `${encode({ alg: 'none', typ: 'JWT' })}.${encode({
    sub: 'user-1',
    preferred_username: 'admin-ebank',
    exp: Math.floor(Date.now() / 1000) + 600,
    realm_access: { roles },
  })}.sig`;
}

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([])],
    }).compileComponents();
  });

  it('creates the app shell and renders unauthenticated navigation links', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.brand-name')?.textContent).toContain('Ebank');
    expect(compiled.textContent).toContain('Connexion');
    expect(compiled.textContent).toContain('Inscription');
  });

  it('shows admin navigation links when an ADMIN user is authenticated', () => {
    const auth = TestBed.inject(AuthService);
    auth.setSessionFromToken(makeToken(['USER', 'ADMIN']));

    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Mes comptes');
    expect(compiled.textContent).toContain('Admin Clients');
    expect(compiled.textContent).toContain('Admin Comptes');
    expect(compiled.textContent).toContain('admin-ebank');
  });
});
