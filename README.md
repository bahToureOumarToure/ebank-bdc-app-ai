# Ebank BDC App

Microservice bancaire **agentique** construit avec **Java 21**, **Spring Boot** et **Spring AI**.
Le service expose ses opérations en **REST**, **GraphQL**, **gRPC** et **MCP** (Model Context Protocol), pour qu'un **agent IA** basé sur un LLM puisse piloter des opérations bancaires en langage naturel.

> Projet d'apprentissage et de portfolio : bonnes pratiques Java/Spring, Git/GitHub, QA et CI/CD.

## Architecture

Voir [docs/architecture.md](docs/architecture.md).

## Stack

| Domaine | Technologies |
|---|---|
| Langage | Java 21 (LTS) |
| Framework | Spring Boot, Spring Data JPA |
| Connecteurs | REST, GraphQL, gRPC, MCP |
| IA | Spring AI (serveur et client MCP), LLM |
| Base de données | H2 (dev) |
| Build / QA | Maven, JUnit 5, JaCoCo, Spotless |
| CI/CD | GitHub Actions |

## Feuille de route

- [ ] **0. Setup** : dépôt, conventions Git, CI GitHub Actions
- [ ] **1. Socle Ebank-Service** : entités Account / Transaction, règles métier, API REST, tests
- [ ] **2. GraphQL + gRPC**
- [ ] **3. Serveur MCP** (Spring AI)
- [ ] **4. Agent IA** (client MCP + LLM)
- [ ] **Plus tard** : Discord / Telegram / WhatsApp, Kafka, Gateway, Eureka, Config, Keycloak

## Conventions Git

- `main` protégée : aucun push direct, tout passe par une Pull Request avec la CI au vert.
- Branches : `feature/<sujet>`, `fix/<sujet>`, `chore/<sujet>`, `docs/<sujet>`.
- Commits au format [Conventional Commits](https://www.conventionalcommits.org/fr/) : `feat: ...`, `fix: ...`, `test: ...`, `docs: ...`, `chore: ...`.

## Lancer le projet

_À compléter à l'étape 1._

## JDK requis

Installer un JDK 21 et configurer `JAVA_HOME` pour pointer sur son dossier d'installation avant d'exécuter Maven.
Vérifier avec `java -version` et `mvn -version` ; depuis un module, les wrappers sont disponibles avec
`.\mvnw.cmd -version` (Windows) ou `./mvnw -version` (macOS/Linux). Les commandes doivent annoncer Java 21.
