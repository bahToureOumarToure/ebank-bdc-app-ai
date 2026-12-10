export type UserRole = 'USER' | 'ADMIN';

export interface AuthUser {
  sub: string;
  username: string;
  name: string;
  email: string;
  roles: UserRole[];
}

export interface AuthSession {
  accessToken: string;
  idToken?: string;
  expiresAt: number;
  user: AuthUser;
}

export interface OidcTokenResponse {
  access_token: string;
  id_token?: string;
  expires_in?: number;
  token_type?: string;
}
