import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { computed, inject, Injectable, InjectionToken, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { getRuntimeConfig } from '../config/runtime-config';
import { AuthSession, AuthUser, OidcTokenResponse, UserRole } from '../models/auth.model';

export const OIDC_NAVIGATOR = new InjectionToken<(url: string) => void>('OIDC_NAVIGATOR', {
  providedIn: 'root',
  factory: () => (url: string) => window.location.assign(url),
});

const STORAGE_STATE_KEY = 'ebank_oidc_state';
const STORAGE_VERIFIER_KEY = 'ebank_oidc_verifier';
const STORAGE_RETURN_KEY = 'ebank_oidc_return';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly navigateExternal = inject(OIDC_NAVIGATOR);

  // Le jeton reste exclusivement en mémoire (signal), jamais en localStorage.
  private readonly sessionState = signal<AuthSession | null>(null);

  readonly session = this.sessionState.asReadonly();
  readonly user = computed<AuthUser | null>(() => this.sessionState()?.user ?? null);
  readonly roles = computed<UserRole[]>(() => this.sessionState()?.user.roles ?? []);
  readonly isAuthenticated = computed<boolean>(() => {
    const current = this.sessionState();
    return current !== null && current.expiresAt > Date.now();
  });
  readonly isAdmin = computed<boolean>(() => this.roles().includes('ADMIN'));
  readonly accessToken = computed<string | null>(() =>
    this.isAuthenticated() ? (this.sessionState()?.accessToken ?? null) : null,
  );

  hasRole(role: UserRole): boolean {
    return this.isAuthenticated() && this.roles().includes(role);
  }

  async login(returnUrl?: string): Promise<void> {
    const targetUrl = await this.buildAuthorizationUrl('login', returnUrl);
    this.navigateExternal(targetUrl);
  }

  async register(): Promise<void> {
    const targetUrl = await this.buildAuthorizationUrl('register', '/onboarding');
    this.navigateExternal(targetUrl);
  }

  async buildAuthorizationUrl(mode: 'login' | 'register', returnUrl?: string): Promise<string> {
    const verifier = randomBase64Url(32);
    const state = randomBase64Url(16);
    const challenge = await sha256Base64Url(verifier);

    sessionStorage.setItem(STORAGE_STATE_KEY, state);
    sessionStorage.setItem(STORAGE_VERIFIER_KEY, verifier);
    sessionStorage.setItem(STORAGE_RETURN_KEY, sanitizeReturnUrl(returnUrl));

    const { keycloak } = getRuntimeConfig();
    const endpoint = mode === 'register' ? 'registrations' : 'auth';
    const params = new URLSearchParams({
      client_id: keycloak.clientId,
      redirect_uri: keycloak.redirectUri,
      response_type: 'code',
      scope: 'openid profile email',
      state,
      code_challenge: challenge,
      code_challenge_method: 'S256',
    });
    return `${keycloak.issuerUrl}/protocol/openid-connect/${endpoint}?${params.toString()}`;
  }

  async handleCallback(code: string, state: string): Promise<string> {
    let verifier: string | null = null;
    let expectedState: string | null = null;
    let returnUrl = '/accounts';

    try {
      expectedState = sessionStorage.getItem(STORAGE_STATE_KEY);
      verifier = sessionStorage.getItem(STORAGE_VERIFIER_KEY);
      returnUrl = sanitizeReturnUrl(sessionStorage.getItem(STORAGE_RETURN_KEY));
    } finally {
      sessionStorage.removeItem(STORAGE_STATE_KEY);
      sessionStorage.removeItem(STORAGE_VERIFIER_KEY);
      sessionStorage.removeItem(STORAGE_RETURN_KEY);
    }

    if (!code || !state || !expectedState || expectedState !== state || !verifier) {
      throw new Error("État OIDC invalide ou expiré lors du retour d'authentification.");
    }

    const { keycloak } = getRuntimeConfig();
    const body = new HttpParams()
      .set('grant_type', 'authorization_code')
      .set('client_id', keycloak.clientId)
      .set('code', code)
      .set('redirect_uri', keycloak.redirectUri)
      .set('code_verifier', verifier);

    const tokenUrl = `${keycloak.issuerUrl}/protocol/openid-connect/token`;
    const response = await firstValueFrom(
      this.http.post<OidcTokenResponse>(tokenUrl, body.toString(), {
        headers: new HttpHeaders({
          'Content-Type': 'application/x-www-form-urlencoded',
        }),
      }),
    );

    if (!response?.access_token) {
      throw new Error("Aucun jeton d'accès reçu depuis Keycloak.");
    }
    this.setSessionFromToken(response.access_token, response.id_token, response.expires_in);
    return returnUrl;
  }

  setSessionFromToken(accessToken: string, idToken?: string, expiresInSeconds?: number): void {
    const payload = decodeJwtPayload(accessToken);
    const sub = typeof payload['sub'] === 'string' ? payload['sub'] : '';
    if (!sub) {
      throw new Error('Jeton JWT invalide : identifiant sub absent.');
    }

    const username =
      typeof payload['preferred_username'] === 'string' ? payload['preferred_username'] : sub;
    const name = typeof payload['name'] === 'string' ? payload['name'] : username;
    const email = typeof payload['email'] === 'string' ? payload['email'] : '';
    const roles = extractRealmRoles(payload);

    const expClaim = payload['exp'];
    const expiresAt =
      typeof expClaim === 'number'
        ? expClaim * 1000
        : Date.now() + (expiresInSeconds ?? 300) * 1000;

    this.sessionState.set({
      accessToken,
      idToken,
      expiresAt,
      user: {
        sub,
        username,
        name,
        email,
        roles,
      },
    });
  }

  clearSession(): void {
    this.sessionState.set(null);
  }

  logout(): void {
    const idToken = this.sessionState()?.idToken;
    this.clearSession();
    if (idToken) {
      const { keycloak } = getRuntimeConfig();
      const params = new URLSearchParams({
        post_logout_redirect_uri: keycloak.postLogoutRedirectUri,
        id_token_hint: idToken,
      });
      this.navigateExternal(
        `${keycloak.issuerUrl}/protocol/openid-connect/logout?${params.toString()}`,
      );
      return;
    }
    void this.router.navigate(['/login']);
  }
}

export function sanitizeReturnUrl(rawUrl: string | null | undefined): string {
  if (!rawUrl || !rawUrl.startsWith('/') || rawUrl.startsWith('//') || rawUrl.includes('\\')) {
    return '/accounts';
  }
  return rawUrl;
}

function randomBase64Url(byteLength: number): string {
  const bytes = new Uint8Array(byteLength);
  globalThis.crypto.getRandomValues(bytes);
  return toBase64Url(bytes);
}

async function sha256Base64Url(input: string): Promise<string> {
  const encoded = new TextEncoder().encode(input);
  const digest = await globalThis.crypto.subtle.digest('SHA-256', encoded);
  return toBase64Url(new Uint8Array(digest));
}

function toBase64Url(bytes: Uint8Array): string {
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function decodeJwtPayload(token: string): Record<string, unknown> {
  const segments = token.split('.');
  if (segments.length < 2) {
    throw new Error('Format JWT invalide.');
  }
  const base64 = segments[1].replace(/-/g, '+').replace(/_/g, '/');
  const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  const json = new TextDecoder().decode(bytes);
  const parsed: unknown = JSON.parse(json);
  if (!parsed || typeof parsed !== 'object') {
    throw new Error('Contenu JWT invalide.');
  }
  return parsed as Record<string, unknown>;
}

function extractRealmRoles(payload: Record<string, unknown>): UserRole[] {
  const realmAccess = payload['realm_access'];
  if (!realmAccess || typeof realmAccess !== 'object') {
    return [];
  }
  const rawRoles = (realmAccess as Record<string, unknown>)['roles'];
  if (!Array.isArray(rawRoles)) {
    return [];
  }
  const roles = new Set<UserRole>();
  for (const role of rawRoles) {
    if (typeof role === 'string') {
      const upper = role.trim().toUpperCase();
      if (upper === 'USER' || upper === 'ADMIN') {
        roles.add(upper);
      }
    }
  }
  return Array.from(roles);
}
