# ADR-003 — Sécurité OAuth2 / OIDC Keycloak et propagation du JWT

- Statut : accepté
- Date : 2026-12-10

## Contexte

L'étape 11 sécurise l'architecture microservices (Gateway WebFlux, `account-service`, `customer-service` et `ebank-ai-agent`) avec Keycloak (realm `ebank`, rôles `USER` et `ADMIN`). Le frontend Angular (étape 12) utilisera le flux OAuth2 Authorization Code + PKCE avec le client public `ebank-front`, tandis qu'un client confidentiel `ebank-backend` sert aux usages back-office / comptes de service sans qu'aucun secret réel ne soit committé dans Git.

## Décision

1. **Keycloak 26.8.2 conteneurisé** :
   - Exposé sur `http://localhost:8180` via `docker-compose.yml` (`start-dev --import-realm`) avec `infra/keycloak/realm-ebank.json`.
   - Aucun mot de passe ni `client-secret` n'est inscrit dans `realm-ebank.json` pour rester conforme à Gitleaks ; `.env.example` fournit uniquement des valeurs factices.

2. **Gateway en OAuth2 Resource Server + relais explicite du Bearer JWT** :
   - Plutôt que d'activer `spring-boot-starter-oauth2-client` et `TokenRelayGatewayFilterFactory` (adaptés à un BFF à session cookie), `api-gateway-service` reste un **OAuth2 Resource Server** stateless validant le JWT envoyé par Angular (PKCE) et garantissant la propagation du header `Authorization: Bearer <token>` via `JwtTokenRelayGlobalFilter`.
   - Les requêtes `OPTIONS` (preflight CORS), `/actuator/health/**` et `/fallback/**` restent accessibles sans jeton afin de ne pas bloquer le CORS navigateur ni les sondes de santé.

3. **Propagation inter-services et mapping des rôles Keycloak** :
   - Chaque service extrait `realm_access.roles` (normalisés en `ROLE_USER` / `ROLE_ADMIN`) avec `KeycloakJwtAuthenticationConverter` (ou variante réactive sur la Gateway).
   - `account-service` propage le JWT vers `customer-service` via `FeignJwtRelayInterceptor`.
   - `ebank-ai-agent` propage le JWT utilisateur vers les serveurs MCP `account-mcp` et `customer-mcp` (en protocole Streamable HTTP) via `McpTransportContext` (`McpClientCustomizer<McpClient.SyncSpec>`) et `McpSyncHttpClientRequestCustomizer`, garantissant le relais sur tous les threads asynchrones.

4. **Profil `dev` et isolation des tests** :
   - Swagger/OpenAPI, GraphiQL et la console H2 ne sont exposés publiquement que lorsque le profil Spring `dev` est actif ; hors `dev`, ces routes exigent un JWT valide.
   - En profil `test`, `issuer-uri` est vidé et remplacé par un `jwk-set-uri` paresseux, avec `JwtDecoder` mocké et les helpers Spring Security Test (`jwt()`, `@WithMockUser`), garantissant des tests 100 % hors ligne sans Keycloak démarré.

5. **Protection CSRF active avec exemption Bearer JWT** :
   - La protection CSRF de Spring Security reste activée sur les quatre services (aucun appel à `csrf().disable()`).
   - En WebMVC (`account-service`, `customer-service`, `ebank-ai-agent`), `OAuth2ResourceServerConfigurer` exempte automatiquement les requêtes porteuses d'un en-tête `Authorization: Bearer` via `BearerTokenRequestMatcher` ; seul `/h2-console/**` est exempté sous profil `dev`.
   - En WebFlux (`api-gateway-service`), `GatewaySecurityConfig` combine `CsrfWebFilter.DEFAULT_CSRF_MATCHER`, la négation de `ServerBearerTokenAuthenticationConverter` et `/fallback/**` (pour les redirections POST CircuitBreaker).

## Conséquences

- Toute requête de lecture non authentifiée (ou d'écriture non Bearer munie d'un jeton CSRF) vers `/api/**`, `/graphql`, `/mcp` ou `/chat/**` renvoie `401 Unauthorized` au format `ProblemDetail` ; une requête modificative sans jeton `Bearer` ni jeton CSRF renvoie `403 Forbidden`.
- Toute opération réservée à `ADMIN` appelée par un utilisateur `USER` renvoie `403 Forbidden` au format `ProblemDetail` (REST) ou `ErrorType.FORBIDDEN` (GraphQL).
- À l'étape 11b, `Customer.userId` (`sub` du JWT) et les endpoints `/me` complèteront cette couche avec le contrôle de propriété au niveau du service.
