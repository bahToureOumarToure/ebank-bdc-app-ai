# ADR-004 — Identité Keycloak ↔ Client, Onboarding self-service, Endpoints `/me` et Contrôle de propriété

- Statut : accepté
- Date : 2026-12-10

## Contexte

L'étape 11 a transformé les microservices en **OAuth2 Resource Servers** validant les JWT Keycloak et propageant `Authorization: Bearer`. À l'étape 11b, un utilisateur ayant créé son compte sur Keycloak (avec le rôle `USER`) ne doit pouvoir voir et manipuler que **son propre profil client** et **ses propres comptes bancaires**, sans jamais pouvoir fournir un `customerId` arbitraire ni accéder aux ressources d'un autre client.

## Décision

1. **Inscription self-service et lien `Customer.userId` ↔ `sub` Keycloak** :
   - `infra/keycloak/realm-ebank.json` active `"registrationAllowed": true`, `"verifyEmail": true` et attribue automatiquement le rôle `USER` via `"defaultRole"` (`default-roles-ebank`).
   - L'entité `Customer` ajoute `userId` (`user_id`, contrainte et index **unique** `idx_customer_user_id` sur `customer`), `phone` optionnel et `discordUserId` (`discord_user_id`, unique).
   - `POST /api/customers/me` est **idempotent** : il lit `sub` depuis le JWT courant (jamais depuis le corps HTTP), crée le `Customer` (`201 Created`) au premier appel ou retourne le `Customer` existant (`200 OK`) s'il existe déjà. `GET /api/customers/me` retourne le profil du porteur du JWT.

2. **Cycle de vie d'ouverture de compte & opérations `/me`** :
   - `AccountStatus` inclut `PENDING`, `CREATED`, `ACTIVATED`, `SUSPENDED` et `BLOCKED`.
   - `POST /api/accounts/me` (`accountType`, `currency`) résout `customerId` via Feign `GET /api/customers/me` (jamais fourni par le client), crée le compte avec un solde initial `0` et le statut `PENDING`.
   - `PATCH /api/accounts/{accountId}/status` (réservé `ADMIN`) permet d'activer (`ACTIVATED`), suspendre (`SUSPENDED`) ou bloquer (`BLOCKED`) un compte. Les comptes créés par l'admin (`POST /api/accounts`) et les données d'amorçage démarrent en statut `ACTIVATED`.
   - Toute opération `credit`, `debit` ou `transfer` vérifie que le(s) compte(s) sont `ACTIVATED` (`422 Unprocessable Entity` via `AccountNotActiveException` sinon), avec journalisation d'audit structurée et assainie (`actor`, `action`, `accountId`, `amount`, horodatage, sans jamais journaliser le JWT ni des caractères de contrôle).

3. **Contrôle strict de propriété côté service (`403 Forbidden`)** :
   - Les endpoints globaux (`GET /api/customers`, `GET /api/accounts`, GraphQL `getAll*`, gRPC `AccountService`) sont réservés à `ADMIN` (`@PreAuthorize("hasRole('ADMIN')")`).
   - Sur `GET /api/customers/{id}`, `GET /api/accounts/{accountId}`, `GET /api/accounts/{accountId}/transactions` et les routes `/api/accounts/me/**`, la couche métier vérifie `resource.customerId == currentCustomer.id` (ou `customer.userId == jwt.sub`) pour tout utilisateur non `ADMIN` et lève `AccessDeniedException` (`403 ProblemDetail` en REST, `ErrorType.FORBIDDEN` en GraphQL).

4. **Agent IA & liaison Discord par code à usage unique** :
   - `GET /chat` et `POST /chat/confirm` préfixent systématiquement le `conversationId` par le `sub` du JWT authentifié (`<sub_sha_or_sub>:<conversationId>`) afin d'isoler les sessions et approbations d'outils entre utilisateurs.
   - `account-service` et `customer-service` exposent des tools MCP personnels (`getMyProfile`, `getMyAccounts`, `getMyAccountById`, `getMyAccountTransactions`, `openMyAccount`, `creditMyAccount`, `debitMyAccount`, `transferFromMyAccount`) dérivant le `customerId` côté serveur à partir du JWT relayé, sans paramètre `customerId` contrôlé par le LLM.
   - `DiscordIdentityLinkService` génère un code éphémère à usage unique via `POST /chat/discord-link-code` (`SecureRandom`, TTL 10 min). Sur Discord, tout message d'un utilisateur non lié est refusé jusqu'à validation via `!link <CODE>`.

## Conséquences

- Les utilisateurs `USER` disposent d'un parcours complet de self-service (`/api/customers/me`, `/api/accounts/me`, `/chat`) strictement cloisonné à leurs propres données.
- Toute tentative d'accès cross-tenant par un `USER` échoue en `403 Forbidden` au niveau du service, même en cas d'appel direct hors gateway Angular.
- `angular-front/` (ADR-001) et `.github/workflows/security.yml` (ADR-002) restent inchangés ; l'UI front utilisera ces contrats à l'étape 12.
