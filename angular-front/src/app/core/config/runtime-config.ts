import { environment } from '../../../environments/environment';

export interface RuntimeConfigOverrides {
  apiUrl?: string;
  keycloakIssuerUrl?: string;
  keycloakClientId?: string;
  appPublicUrl?: string;
  redirectUri?: string;
  postLogoutRedirectUri?: string;
}

export interface AppRuntimeConfig {
  apiUrl: string;
  keycloak: {
    issuerUrl: string;
    clientId: string;
    redirectUri: string;
    postLogoutRedirectUri: string;
  };
}

declare global {
  interface Window {
    __EBANK_CONFIG__?: RuntimeConfigOverrides;
  }
}

function cleanText(value: string | undefined): string | undefined {
  const trimmed = value?.trim();
  return trimmed ? trimmed : undefined;
}

function stripTrailingSlash(value: string | undefined): string | undefined {
  const cleaned = cleanText(value);
  return cleaned ? cleaned.replace(/\/+$/, '') : undefined;
}

export function getRuntimeConfig(): AppRuntimeConfig {
  const overrides = typeof window !== 'undefined' ? (window.__EBANK_CONFIG__ ?? {}) : {};

  const apiUrl = stripTrailingSlash(overrides.apiUrl) ?? environment.apiUrl;
  const issuerUrl =
    stripTrailingSlash(overrides.keycloakIssuerUrl) ?? environment.keycloak.issuerUrl;
  const clientId = cleanText(overrides.keycloakClientId) ?? environment.keycloak.clientId;
  const appPublicUrl = stripTrailingSlash(overrides.appPublicUrl);

  const currentOrigin = typeof window !== 'undefined' ? (window.location?.origin ?? '') : '';
  const browserOrigin =
    /^https?:\/\/.+/.test(currentOrigin) && !/^http:\/\/localhost(:3000)?$/.test(currentOrigin)
      ? stripTrailingSlash(currentOrigin)
      : undefined;

  const baseAppOrigin = appPublicUrl ?? browserOrigin;

  const redirectUri =
    cleanText(overrides.redirectUri) ??
    (baseAppOrigin ? `${baseAppOrigin}/auth/callback` : environment.keycloak.redirectUri);
  const postLogoutRedirectUri =
    cleanText(overrides.postLogoutRedirectUri) ??
    (baseAppOrigin ? `${baseAppOrigin}/login` : environment.keycloak.postLogoutRedirectUri);

  return {
    apiUrl,
    keycloak: {
      issuerUrl,
      clientId,
      redirectUri,
      postLogoutRedirectUri,
    },
  };
}
