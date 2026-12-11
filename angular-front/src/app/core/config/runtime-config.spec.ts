import { environment } from '../../../environments/environment';
import { getRuntimeConfig } from './runtime-config';

describe('getRuntimeConfig', () => {
  afterEach(() => {
    delete window.__EBANK_CONFIG__;
  });

  it('falls back to environment defaults when window.__EBANK_CONFIG__ is absent or blank', () => {
    expect(getRuntimeConfig()).toEqual({
      apiUrl: environment.apiUrl,
      keycloak: {
        issuerUrl: environment.keycloak.issuerUrl,
        clientId: environment.keycloak.clientId,
        redirectUri: environment.keycloak.redirectUri,
        postLogoutRedirectUri: environment.keycloak.postLogoutRedirectUri,
      },
    });

    window.__EBANK_CONFIG__ = {
      apiUrl: '   ',
      keycloakIssuerUrl: '',
      keycloakClientId: '  ',
      appPublicUrl: '',
    };

    expect(getRuntimeConfig()).toEqual({
      apiUrl: environment.apiUrl,
      keycloak: {
        issuerUrl: environment.keycloak.issuerUrl,
        clientId: environment.keycloak.clientId,
        redirectUri: environment.keycloak.redirectUri,
        postLogoutRedirectUri: environment.keycloak.postLogoutRedirectUri,
      },
    });
  });

  it('applies production HTTPS overrides, strips trailing slashes and derives redirect URIs from appPublicUrl', () => {
    window.__EBANK_CONFIG__ = {
      apiUrl: ' https://api.ebank.example.com/ ',
      keycloakIssuerUrl: 'https://sso.ebank.example.com/realms/ebank///',
      keycloakClientId: ' ebank-prod ',
      appPublicUrl: 'https://app.ebank.example.com/',
    };

    expect(getRuntimeConfig()).toEqual({
      apiUrl: 'https://api.ebank.example.com',
      keycloak: {
        issuerUrl: 'https://sso.ebank.example.com/realms/ebank',
        clientId: 'ebank-prod',
        redirectUri: 'https://app.ebank.example.com/auth/callback',
        postLogoutRedirectUri: 'https://app.ebank.example.com/login',
      },
    });
  });

  it('prefers explicit redirectUri and postLogoutRedirectUri over appPublicUrl', () => {
    window.__EBANK_CONFIG__ = {
      appPublicUrl: 'https://app.ebank.example.com',
      redirectUri: 'https://custom.example.com/cb',
      postLogoutRedirectUri: 'https://custom.example.com/bye',
    };

    expect(getRuntimeConfig().keycloak.redirectUri).toBe('https://custom.example.com/cb');
    expect(getRuntimeConfig().keycloak.postLogoutRedirectUri).toBe(
      'https://custom.example.com/bye',
    );
  });
});
