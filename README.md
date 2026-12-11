# Ebank BDC App

Plateforme bancaire **agentique** en architecture microservices construite avec **Java 21**, **Spring Boot 4.2**, **Spring Cloud 2026**, **Spring AI 2.1**, **Angular 22**, **Keycloak 26.8** et **Apache Kafka 4.4 (KRaft)**.
Les services exposent leurs opérations en **REST**, **GraphQL**, **gRPC** et **MCP** (Model Context Protocol) derrière une API Gateway sécurisée par OAuth2/JWT, afin qu'un agent IA (REST `/chat` et Discord JDA) orchestre les opérations bancaires avec confirmation explicite de l'utilisateur.

> Documentation détaillée : [docs/architecture.md](docs/architecture.md) · Décisions d'architecture : [`docs/decisions/`](docs/decisions/ADR-006-docker-containerization-strategy.md) · Guide agent IA : [docs/ai/agent.md](docs/ai/agent.md)

## Architecture

```mermaid
flowchart LR
    Browser["Navigateur / Angular 22 (4200)"] -->|OIDC PKCE| Keycloak["Keycloak 26 (8180)"]
    Keycloak -->|SMTP 1025 / prod 587| Mailpit["Mailpit dev (8025) / SMTP prod"]
    Browser -->|Bearer JWT| Gateway["api-gateway-service (8888)"]
    Discord["Discord (JDA 6.7.0)"] --> Agent["ebank-ai-agent (8083)"]

    Gateway -->|lb://ACCOUNT-SERVICE| Account["account-client (8081 / gRPC 9091)"]
    Gateway -->|lb://CUSTOMER-SERVICE| Customer["customer-Service (8082)"]
    Gateway -->|lb://EBANK-AI-AGENT| Agent

    Account -->|OpenFeign + Resilience4j| Customer
    Account -->|TransactionCreatedEvent| Kafka["Kafka KRaft (9092 / 29092)"]
    Kafka -->|ebank.transactions| Agent

    Agent -->|MCP + JWT| Account
    Agent -->|MCP + JWT| Customer
    Agent -->|OpenAI API| Groq["Groq (openai/gpt-oss-20b)"]

    Account & Customer & Agent & Gateway & Config["config-service (8889)"] --> Eureka["discovery-service (8761)"]
    Account & Customer & Agent & Gateway --> Config
```

## Stack & Services

| Service / Composant | Rôle | Port hôte | Réseau interne Docker |
|---|---|---|---|
| `angular-front` | SPA Angular 22 + Bootstrap 5 (Nginx non-root) | `4200` | `http://angular-front:8080` |
| `api-gateway-service` | API Gateway WebFlux, CORS, CircuitBreaker, Resource Server JWT | `8888` | `http://api-gateway-service:8888` |
| `discovery-service` | Registre Netflix Eureka | `8761` | `http://discovery-service:8761` |
| `config-service` | Spring Cloud Config Server (`config-repo/`) | `8889` | `http://config-service:8889` |
| `account-client` (`account-service`) | Comptes, crédits/débits, REST/GraphQL/gRPC/MCP, producteur Kafka | `8081` (HTTP), `9091` (gRPC) | `http://account-service:8081` |
| `customer-Service` (`customer-service`) | Clients, lien `userId` Keycloak, REST/GraphQL/MCP | `8082` | `http://customer-service:8082` |
| `ebank-ai-agent` | Agent Spring AI 2.1, Session API, MCP client, Discord JDA, consommateur Kafka | `8083` | `http://ebank-ai-agent:8083` |
| `keycloak` | Fournisseur OIDC (realm `ebank`, clients `ebank-front` PKCE & `ebank-backend`) | `8180` | `http://keycloak:8080` |
| `mailpit` | Boîte mail SMTP locale (dev) pour les emails de vérification Keycloak | `8025` (UI), `1025` (SMTP) | `mailpit:1025` |
| `kafka` | Apache Kafka 4.4.0 mode KRaft combiné (topic `ebank.transactions`) | `9092` | `kafka:29092` |

## Lancer le projet

### 1. Stack complète avec Docker Compose (recommandé)

```bash
cp .env.example .env
# Renseigner GROQ_API_KEY (et optionnellement DISCORD_ENABLED=true + DISCORD_TOKEN) dans .env
docker compose up --build
```

Ordre de démarrage orchestré automatiquement par `depends_on` + `healthcheck` :
1. `mailpit`, `keycloak`, `kafka`, `discovery-service`
2. `config-service`
3. `customer-service`, `api-gateway-service`
4. `account-service`
5. `ebank-ai-agent`, `angular-front`

Lors d'une inscription via `/register` en local, Keycloak envoie l'email de vérification vers **Mailpit** : ouvrir <http://localhost:8025> pour cliquer sur le lien de confirmation.

Arrêt complet :
```bash
docker compose down -v
```

### 2. Mode développement local hybride (Maven + Angular CLI)

Démarrer uniquement les briques d'infrastructure dans Docker :
```bash
cp .env.example .env
docker compose up -d mailpit keycloak kafka
```

Puis lancer les microservices Java 21 dans des terminaux séparés dans l'ordre suivant :
```bash
mvn -pl discovery-service spring-boot:run
mvn -pl config-service spring-boot:run
mvn -pl customer-Service spring-boot:run
mvn -pl account-client spring-boot:run
mvn -pl ebank-ai-agent spring-boot:run
mvn -pl api-gateway-service spring-boot:run
```

Et démarrer le frontend Angular 22 :
```bash
cd angular-front
npm ci
npm start
```

### 3. Déploiement hors `localhost` (sans recompiler les images)

Toutes les URLs publiques et la configuration SMTP Keycloak sont injectables à l'exécution via `.env` :

| Variable | Rôle | Exemple production |
|---|---|---|
| `FRONTEND_URL` | Origine publique du front + redirect URIs Keycloak & Angular | `https://app.ebank.example.com` |
| `API_PUBLIC_URL` | URL Gateway injectée au démarrage dans `/env.js` d'Angular | `https://api.ebank.example.com` |
| `CORS_ALLOWED_ORIGINS` | Origines autorisées par la Gateway (séparées par virgules) | `https://app.ebank.example.com` |
| `KEYCLOAK_PUBLIC_URL` | URL publique Keycloak (`KC_HOSTNAME`) derrière reverse-proxy | `https://sso.ebank.example.com` |
| `KEYCLOAK_ISSUER_URI` | Émetteur OIDC (`iss`) attendu par les JWT côté navigateur & backend | `https://sso.ebank.example.com/realms/ebank` |
| `KEYCLOAK_START_COMMAND` | Mode Keycloak (`start-dev` en local, `start` en prod avec BDD + TLS) | `start` |
| `KEYCLOAK_VERIFY_EMAIL` | Exiger la vérification d'adresse email à l'inscription (`true`/`false`) | `true` |
| `KEYCLOAK_SMTP_HOST` / `PORT` | Relais SMTP production (Resend, Brevo, AWS SES, SendGrid…) | `smtp.resend.com` / `587` |
| `KEYCLOAK_SMTP_FROM` | Expéditeur vérifié (SPF/DKIM/DMARC sur votre domaine) | `no-reply@ebank.example.com` |
| `KEYCLOAK_SMTP_STARTTLS` / `SSL` | Chiffrement SMTP (`STARTTLS=true` sur `587`, ou `SSL=true` sur `465`) | `true` / `false` |
| `KEYCLOAK_SMTP_AUTH` / `USER` / `PASSWORD` | Authentification auprès du relais SMTP (jamais committée dans Git) | `true` / `<user>` / `<secret>` |
| `KAFKA_EXTERNAL_HOST` | Hôte annoncé par Kafka sur le listener externe `9092` | `kafka.ebank.example.com` |

> **Production & Mailpit** : `mailpit` est uniquement destiné au développement local. En production, ne déployez pas le service `mailpit` (ou démarrez avec `docker compose up -d --scale mailpit=0`) et pointez `KEYCLOAK_SMTP_*` vers votre relais SMTP externe. Note : `--import-realm` utilise `IGNORE_EXISTING` ; sur un Keycloak déjà connecté à une base persistante, une modification ultérieure du SMTP se fait via l'Admin Console (`Realm settings -> Email`) ou `kcadm.sh`.

## Vérification et URLs de test

| Vérification | Commande / URL |
|---|---|
| Interface Angular | <http://localhost:4200> |
| Boîte mail locale (Mailpit) | <http://localhost:8025> |
| Découverte OIDC Keycloak | `curl -s http://localhost:8180/realms/ebank/.well-known/openid-configuration` |
| Tableau de bord Eureka | <http://localhost:8761> |
| Santé Actuator (tous services) | `curl -s http://localhost:<PORT>/actuator/health` (`8761`, `8889`, `8082`, `8081`, `8083`, `8888`) |
| Config centralisée | `curl -s http://localhost:8889/account-service/default` |
| Garde-fou OAuth2 Gateway | `curl -i http://localhost:8888/api/accounts/me` (attendu `401`) |
| Endpoint protégé avec JWT | `curl -H "Authorization: Bearer $TOKEN" http://localhost:8888/api/accounts/me` |
| GraphiQL (profil `dev`) | <http://localhost:8081/graphiql> et <http://localhost:8082/graphiql> |
| gRPC (`account-client`) | `grpcurl -plaintext -H "Authorization: Bearer $TOKEN" localhost:9091 list` |
| Agent IA (`/chat` & `/chat/confirm`) | `curl -H "Authorization: Bearer $TOKEN" "http://localhost:8888/chat?query=Liste%20mes%20comptes&conversationId=demo-1"` |
| Build & QA backend complets | `mvn -B verify` (JaCoCo >= 70 % sur `service/`, Spotless, Enforcer `dependencyConvergence`) |
| Lint, tests & build Angular | `cd angular-front && npm run lint && npm test -- --watch=false && npm run build` |
| Validation Compose | `docker compose config -q` |

## Feuille de route

- [x] **0. Setup** : dépôt, conventions Git, CI & workflows sécurité GitHub Actions (ADR-001, ADR-002)
- [x] **1–4. Fondations** : POM parent Java 21, `account-client`, `customer-Service`, OpenFeign + Resilience4j
- [x] **5–9. Protocoles & Agent IA** : GraphQL, gRPC (`account.proto`), MCP, Spring AI 2.1 + Session API + confirmation 2 temps, Discord JDA 6.7.0
- [x] **10–11b. Infra, Sécurité & Identité** : `config-service`, `api-gateway-service`, Keycloak OAuth2/JWT + propagation (ADR-003), `/me` et propriété (ADR-004)
- [x] **12–13. Frontend & CI/CD** : SPA Angular 22 standalone/signals, CI matricielle Java/Angular + Gitleaks/OSV/CodeQL
- [x] **14. Événementiel Kafka** : Kafka KRaft, `TransactionCreatedEvent` `AFTER_COMMIT` et consommateur idempotent (ADR-005)
- [x] **15. Conteneurisation Docker** : Dockerfiles multi-stage Java 21 & Angular, stack `docker-compose.yml` complète (incluant Mailpit dev + SMTP prod), `README.md` final (ADR-006)
- [ ] **Extensions « senior » optionnelles** (`prompt-agent-ebank.md` §8) : verrouillage optimiste `@Version`, `Idempotency-Key`, OpenTelemetry/Zipkin, évaluation Spring AI, RAG PGVector, Saga/Outbox.

## Prérequis & Conventions Git

- **JDK 21** requis (`JAVA_HOME` pointant vers Java 21, contrôlé par `maven-enforcer-plugin`) et **Node.js 22 LTS** pour le build Angular local.
- **Docker 24+ / Docker Compose v2+** avec BuildKit actif pour la stack conteneurisée.
- **Branches & PR** : `dev` (intégration) et `main` protégée ; une branche `feature/<sujet>` ou `chore/<sujet>` par étape, commits [Conventional Commits](https://www.conventionalcommits.org/fr/), aucun secret dans Git.
