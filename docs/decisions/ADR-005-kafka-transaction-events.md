# ADR-005 — Architecture événementielle Kafka (KRaft) & Événements de transaction

- Statut : accepté
- Date : 2026-12-10

## Contexte

Jusqu'à l'étape 12, toutes les interactions entre services reposaient exclusivement sur des appels synchrones (OpenFeign REST, GraphQL, gRPC, MCP). Pour découpler la journalisation d'événements bancaires, la notification temps réel et les futures évolutions réactives, l'étape 14 introduit Apache Kafka autour du topic `ebank.transactions`.

## Décision

1. **Apache Kafka 4.4.0 en mode KRaft sans ZooKeeper** :
   - Déclaré dans `docker-compose.yml` sur l'image officielle `apache/kafka:4.4.0` en mode combiné `broker,controller` (port hôte `9092`, listener interne Docker `kafka:29092`, quorum `1@kafka:9093`), sans dépendance ZooKeeper.
   - `Topic` par défaut : `ebank.transactions` avec `3` partitions et clé de partitionnement égale à `accountId` afin de préserver l'ordre chronologique des événements par compte.

2. **Contrat JSON versionné (`schemaVersion = 1`) sans couplage de classes Java** :
   - Producteur (`account-service`) et consommateur (`ebank-ai-agent`) utilisent `StringSerializer` / `StringDeserializer` et sérialisent/désérialisent explicitement `TransactionCreatedEvent` (`schemaVersion = 1`) via Jackson 3 (`tools.jackson.databind.json.JsonMapper`).
   - Ce choix évite les en-têtes `__TypeId__` spécifiques à la JVM et supprime les risques liés aux listes `spring.kafka.consumer.properties.spring.json.trusted.packages`.
   - Chaque événement transporte `eventId` (UUID), `schemaVersion`, `transactionId`, `accountId`, `customerId`, `transactionType`, `amount`, `currency`, `balanceAfter`, `actorId` et `occurredAt`, ainsi que les en-têtes Kafka `event-id`, `event-type` et `schema-version`.

3. **Publication transactionnelle non bloquante côté `account-service`** :
   - `EBankService` émet un `TransactionCreatedEvent` applicatif uniquement après validation et persistance réussie (`applyCredit`, `applyDebit`).
   - `TransactionEventKafkaPublisher` écoute l'événement avec `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)` afin de ne jamais publier sur Kafka une transaction qui aurait subi un rollback SQL.
   - L'envoi Kafka (`max.block.ms=2000`) s'exécute sur un `Executor` dédié et intercepte toute panne du broker pour ne pas compromettre la réponse d'une opération déjà validée en base.

4. **Consommateur idempotent borné et notification Discord côté `ebank-ai-agent`** :
   - `TransactionEventListener` consomme `ebank.transactions` (`group-id: ebank-ai-agent`) et isole les messages JSON corrompus (*poison pills*) sans bloquer la partition.
   - `TransactionEventProcessor` déduplique par `eventId` dans un cache concurrent borné en mémoire (10 000 identifiants, éviction FIFO via `ConcurrentLinkedDeque`), vérifie la version `schemaVersion == 1`, assainit les logs contre l'injection de retours chariot (`CR`/`LF`), et déclenche facultativement un message privé Discord via `DiscordIdentityLinkService` si le client a lié son compte via `!link`.

## Conséquences

- Les tests unitaires et `@SpringBootTest` existants s'exécutent hors ligne (`ebank.kafka.enabled=false` sous profil `test`), tandis que des tests d'intégration dédiés vérifient la chaîne complète avec `@EmbeddedKafka` en mode KRaft.
- À l'étape 15 (`chore(docker)`), les conteneurs `account-service` et `ebank-ai-agent` se connecteront au listener interne `kafka:29092`.
