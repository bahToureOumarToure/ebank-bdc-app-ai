#!/bin/sh
set -eu

# Échappe les backslashes, guillemets et retours ligne avant écriture dans le littéral JS.
escape_js() {
  printf '%s' "${1:-}" | sed 's/\\/\\\\/g; s/"/\\"/g' | tr -d '\r\n'
}

cat <<EOF >/tmp/ebank-env.js
window.__EBANK_CONFIG__ = {
  apiUrl: "$(escape_js "${API_URL:-}")",
  keycloakIssuerUrl: "$(escape_js "${KEYCLOAK_ISSUER_URL:-}")",
  keycloakClientId: "$(escape_js "${KEYCLOAK_CLIENT_ID:-}")",
  appPublicUrl: "$(escape_js "${APP_PUBLIC_URL:-}")",
  redirectUri: "$(escape_js "${OIDC_REDIRECT_URI:-}")",
  postLogoutRedirectUri: "$(escape_js "${OIDC_POST_LOGOUT_REDIRECT_URI:-}")"
};
EOF
