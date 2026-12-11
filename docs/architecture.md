# Architecture — Ebank BDC App

## Vue d'ensemble

L'application **Ebank BDC App** suit une architecture microservices Java 21 / Spring Boot 4.2 + Spring Cloud 2026 + Spring AI 2.1, exposée derrière une API Gateway WebFlux et consommée par une SPA Angular 22 ainsi que par Discord (JDA 6.7.0).

```mermaid
flowchart LR
    User["Client / Navigateur"] -->|HTTP 4200| Front["angular-front (Nginx SPA)"]
    User -->|OIDC PKCE 8180| Keycloak["Keycloak (realm ebank)"]
    Keycloak -->|SMTP 1025 / prod 587| Mailpit["Mailpit dev (8025) / SMTP prod"]
    Front -->|REST Bearer JWT 8888| Gateway["api-gateway-service"]
    Discord["Discord (JDA 6.7.0)"] -->|WebSocket| Agent["ebank-ai-agent (8083)"]

    Gateway -->|lb://ACCOUNT-SERVICE| Account["account-client (8081 HTTP / 9091 gRPC)"]
    Gateway -->|lb://CUSTOMER-SERVICE| Customer["customer-Service (8082)"]
    Gateway -->|lb://EBANK-AI-AGENT| Agent

    Account -->|OpenFeign + Resilience4j| Customer
    Account -->|Kafka AFTER_COMMIT| Kafka["Apache Kafka 4.4 KRaft (9092 / 29092)"]
    Kafka -->|ebank.transactions| Agent

    Agent -->|MCP Streamable HTTP + JWT| Account
    Agent -->|MCP Streamable HTTP + JWT| Customer
    Agent -->|OpenAI API| Groq["Groq LLM (openai/gpt-oss-20b)"]

    Account & Customer & Agent & Gateway & Config["config-service (8889)"] -->|Discovery| Eureka["discovery-service (8761)"]
    Account & Customer & Agent & Gateway -->|Config HTTP| Config
    Config -->|native| Repo["config-repo/"]
```

## Protocoles et modes de communication

| Lien | Protocole / Mécanisme | Détails |
|---|---|---|
| `angular-front` -> `keycloak` | OAuth2 Authorization Code + PKCE | Client public `ebank-front`, rôles `USER` et `ADMIN` |
| `keycloak` -> `mailpit` / SMTP | SMTP (`1025` dev / `587` STARTTLS ou `465` SSL prod) | Vérification d'email à l'inscription (`KEYCLOAK_SMTP_*`), boîte dev sur `8025` |
| `angular-front` -> `api-gateway-service` | HTTP / REST + Bearer JWT | Port `8888`, CORS configurable (`CORS_ALLOWED_ORIGINS`), CircuitBreaker Resilience4j |
| `api-gateway-service` -> microservices | Routage `lb://` via Eureka | Relais explicite du header `Authorization` (`JwtTokenRelayGlobalFilter`) |
| `account-service` -> `customer-service` | OpenFeign + Resilience4j + JWT | Tolérance aux pannes via circuit breaker `customerService` |
| `account-service` externe / outils | REST, GraphQL (`/graphiql`), gRPC (`9091`), MCP (`/mcp`) | Contrat `account.proto`, BigDecimal, erreurs `ProblemDetail` |
| `customer-service` externe / outils | REST, GraphQL (`/graphiql`), MCP (`/mcp`) | Lien `Customer.userId` ↔ JWT `sub`, endpoints `/me` |
| `ebank-ai-agent` -> `account` / `customer` | MCP Streamable HTTP + JWT | Client paresseux (`MCP_CLIENT_INITIALIZED=false`), confirmation en 2 temps pour les écritures |
| `account-service` -> `ebank-ai-agent` | Apache Kafka KRaft (`ebank.transactions`) | `TransactionCreatedEvent` JSON `schemaVersion = 1`, `AFTER_COMMIT`, consommateur idempotent |

## Sécurité et modèle d'identité

- **OAuth2 Resource Server** sur `api-gateway-service`, `account-service`, `customer-service` et `ebank-ai-agent` (`KeycloakJwtAuthenticationConverter` sur `realm_access.roles`).
- **Auto-enrôlement et isolation propriétaire** : `Customer.userId` stocke le `sub` OIDC Keycloak ; les endpoints `/me` limitent les lectures/opérations au propriétaire (`403 Forbidden` sinon), les opérations administratives exigent `ROLE_ADMIN`.
- **Vérification d'email et SMTP paramétrable** : `verifyEmail` et le bloc `smtpServer` du realm `ebank` sont rendus au démarrage depuis `.env` (Mailpit `mailpit:1025` en local, relais SMTP authentifié TLS/SSL en production sans aucun mot de passe committé dans Git).
- **Résolution JWKS en réseau Docker** : le navigateur et les tests locaux échangent avec l'émetteur `http://localhost:8180/realms/ebank` (`KEYCLOAK_ISSUER_URI`), tandis que les conteneurs Spring Boot récupèrent les clés publiques sur le réseau interne Docker via `http://keycloak:8080/realms/ebank/protocol/openid-connect/certs` (`SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI`).
- **Validation des secrets et dépendances** : aucun secret réel dans le dépôt ; `.github/workflows/security.yml` applique Gitleaks, OSV-Scanner, CodeQL et `npm audit`.

## Décisions d'architecture (ADR)

| ADR | Objet | Lien |
|---|---|---|
| ADR-001 | Seuil de bundle Angular 22 | [ADR-001](decisions/ADR-001-angular-bundle-budget.md) |
| ADR-002 | Workflows de sécurité GitHub (Gitleaks, OSV, CodeQL) | [ADR-002](decisions/ADR-002-security-workflows.md) |
| ADR-003 | Sécurité OAuth2 / OIDC Keycloak et propagation du JWT | [ADR-003](decisions/ADR-003-oauth2-jwt-propagation.md) |
| ADR-004 | Inscription self-service, lien `userId`, `/me` et propriété | [ADR-004](decisions/ADR-004-identity-ownership-self-service.md) |
| ADR-005 | Architecture événementielle Kafka KRaft (`TransactionCreatedEvent`) | [ADR-005](decisions/ADR-005-kafka-transaction-events.md) |
| ADR-006 | Stratégie de conteneurisation Docker & Compose | [ADR-006](decisions/ADR-006-docker-containerization-strategy.md) |
