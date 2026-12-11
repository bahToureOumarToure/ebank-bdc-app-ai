# ADR-006 — Stratégie de conteneurisation Docker et Docker Compose

- Statut : accepté
- Date : 2026-12-10

## Contexte

Jusqu'à l'étape 14, seul l'outillage d'infrastructure (`keycloak` et `kafka`) tournait dans `docker-compose.yml` tandis que les six microservices Java 21 et l'application Angular 22 devaient être démarrés manuellement depuis le poste développeur. L'étape 15 doit fournir un `Dockerfile` multi-stage par service et une orchestration `docker compose up --build` complète, reproductible et sans modification invasive du code applicatif.

## Décision

1. **Images multi-stage non-root compatibles glibc (`maven:3.9.9-eclipse-temurin-21` -> `eclipse-temurin:21-jre-noble`)** :
   - Les six microservices utilisent un builder Maven 3.9.9 / JDK 21 (exigé par `maven-enforcer-plugin` et par le binaire natif `protoc` de `account-client`) copiant d'abord le POM parent et les 6 POM enfants afin de préserver le cache Docker du réacteur.
   - Le cache Maven (`/root/.m2`) et un secret BuildKit optionnel `--mount=type=secret,id=maven_settings` permettent d'accélérer les reconstructions locales ou d'injecter un miroir Maven en CI/VM sans figer d'URL privée dans l'image.
   - Le runtime utilise `eclipse-temurin:21-jre-noble` (glibc requise par `zstd-jni`, `snappy-java`, `lz4-java` et Netty gRPC), exécute la JVM sous un utilisateur système non-root `app` et lance `exec java` pour transmettre `SIGTERM`. Les healthchecks Actuator utilisent `bash -c` avec `/dev/tcp/127.0.0.1/<port>` sans installer `curl`.

2. **Frontend Angular 22 servi par `nginxinc/nginx-unprivileged:1.27-alpine`** :
   - L'étape de build `node:22-alpine` exécute `npm ci && npm run build` et publie `dist/angular-front/browser`.
   - L'image finale tourne sans privilèges root sur le port interne `8080` (mappé vers `4200:8080`), avec repli SPA `try_files $uri $uri/ /index.html`, en-têtes HTTP de base et désactivation du cache sur `index.html`.

3. **Résolution réseau Docker pour Keycloak, Eureka, Config Server, Kafka et MCP** :
   - Les URLs codées en `http://localhost:...` dans les `application.properties` / `application.yml` et `config-repo/` sont paramétrées via `${CONFIG_SERVER_URL:http://localhost:8889}` et `${EUREKA_URI:http://localhost:8761/eureka}` tout en conservant les valeurs locales par défaut.
   - **Double configuration OIDC dans Compose** : `KEYCLOAK_ISSUER_URI` reste à `http://localhost:8180/realms/ebank` pour correspondre au claim `iss` des jetons émis vers le navigateur, tandis que `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI` pointe vers `http://keycloak:8080/realms/ebank/protocol/openid-connect/certs` sur le réseau interne `ebank-net` afin d'éviter un appel réseau vers `localhost` depuis les conteneurs.
   - **Initialisation paresseuse du client MCP** : `spring.ai.mcp.client.initialized=${MCP_CLIENT_INITIALIZED:false}` empêche `ebank-ai-agent` d'exécuter un handshake `/mcp` anonyme au démarrage alors que les serveurs MCP exigent un Bearer JWT Keycloak.

4. **Base de données H2 conservée dans ce socle** :
   - `account-service` et `customer-service` n'embarquent ni pilote PostgreSQL ni migrations Flyway/Liquibase dans le plan de base (étapes 1 à 15). La pile Compose conserve donc H2 en mémoire et diffère PostgreSQL à l'extension dédiée (§8 / évolution post-socle).

## Conséquences

- Une seule commande (`docker compose up --build`) démarre les 9 services dans l'ordre garanti par `depends_on` + `condition: service_healthy`.
- Le démarrage hybride hors Docker reste 100 % inchangé grâce aux valeurs par défaut `localhost` et `.env.example`.
- Les bases H2 en mémoire étant éphémères, les données métier sont réinitialisées à chaque redémarrage des conteneurs `account-service` et `customer-service`.
