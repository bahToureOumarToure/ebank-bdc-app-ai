export const environment = {
  production: true,
  apiUrl: 'http://localhost:8888',
  keycloak: {
    issuerUrl: 'http://localhost:8180/realms/ebank',
    clientId: 'ebank-front',
    redirectUri: 'http://localhost:4200/auth/callback',
    postLogoutRedirectUri: 'http://localhost:4200/login',
  },
};
