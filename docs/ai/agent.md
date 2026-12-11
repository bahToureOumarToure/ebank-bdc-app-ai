# Agent bancaire

## Rôle et mémoire

`ebank-ai-agent` répond en français et utilise les tools MCP account et customer pour consulter
les données. Le prompt système versionné se trouve dans
`ebank-ai-agent/src/main/resources/prompts/system.st`; il n'est pas enregistré dans l'historique.
Spring AI 2.1 `SessionAdvisors` associe chaque échange à son `conversationId`. Le dépôt de sessions
est en mémoire : les conversations et les demandes de confirmation disparaissent au redémarrage.

## Connexions et configuration

Le client MCP utilise les connexions `account-mcp` (`ACCOUNT_MCP_URL`, défaut
`http://localhost:8081`) et `customer-mcp` (`CUSTOMER_MCP_URL`, défaut
`http://localhost:8082`), toutes deux sur `/mcp`. Le modèle Groq est configuré avec
`GROQ_API_KEY`; le délai d'attente LLM est de 30 secondes. Discord utilise `DISCORD_TOKEN`.
Les secrets sont fournis par l'environnement, jamais par les fichiers suivis.

## Confirmation des tools

Les tools de lecture connus sont exécutés normalement. Les tools d'écriture et tout nouveau tool
inconnu exigent une confirmation. `GET /chat?query=...&conversationId=...` retourne les appels
à valider et un `confirmationId`; aucun tool d'écriture ne s'exécute à cette étape. Envoyer ensuite
`POST /chat/confirm` avec le même `conversationId`, le `confirmationId` et `approved: true` pour
autoriser la requête, ou `approved: false` pour la refuser. Les identifiants sont vérifiés côté
serveur, consommés une seule fois et expirent après 15 minutes. Une conversation ayant une demande
en attente ne peut pas recevoir un nouveau message avant sa résolution.

**Sécurité OAuth2 / JWT :** depuis les étapes 11 et 11b, les routes HTTP `/chat`, `/chat/confirm` et `/chat/discord-link-code` sont protégées par Keycloak (`AgentSecurityConfig`) et `ebank-ai-agent` relaye le jeton Bearer utilisateur vers `account-mcp` et `customer-mcp` (en protocole Streamable HTTP sur `/mcp`) via `McpTransportContext` et `McpSyncHttpClientRequestCustomizer` (`McpJwtRelayConfiguration`, cf. [ADR-003](../decisions/ADR-003-oauth2-jwt-propagation.md)). Les erreurs LLM (`GROQ_API_KEY` invalide, indisponibilité) ou MCP sont traduites en `ProblemDetail` RFC 9457 sans exposer de secret. Les identifiants `/chat` côté client web respectent l'isolation par utilisateur et `CONVERSATION_ID_PATTERN` (au plus 128 caractères).
Les requêtes chat acceptent au plus 4 000 caractères et les identifiants de conversation au plus
128 caractères (`A-Z`, `a-z`, chiffres, `.`, `_`, `:` et `-`).

## Canal Discord (JDA 6.7.0)

`DiscordAgentListener` utilise JDA (`net.dv8tion:JDA:6.7.0`) avec les intents
`GUILD_MESSAGES`, `DIRECT_MESSAGES` et `MESSAGE_CONTENT`. Il peut être désactivé avec
`DISCORD_ENABLED=false` (actif par défaut, désactivé en profil `test`) ; si `DISCORD_TOKEN` est
vide, `/chat` reste disponible sans démarrer le bot.

Chaque message utilisateur utilise son identifiant Discord comme `conversationId`. Lorsqu'un tool
d'écriture demande une approbation, le bot publie un récapitulatif accompagné de deux boutons
natifs **Confirmer** et **Refuser** (`ebank-confirm:allow|deny:<userId>:<confirmationId>`). Seul
l'auteur initial de la demande peut valider ou refuser l'opération (tout autre utilisateur reçoit une
réponse éphémère de refus) ; une fois l'opération résolue, les boutons sont retirés du message.

## Checklist de test manuel

1. Démarrer account-service et customer-service avec leurs serveurs MCP, puis lancer
   `mvn -pl ebank-ai-agent spring-boot:run`.
2. Consulter des données :
   `GET http://localhost:8083/chat?query=Liste%20mes%20comptes&conversationId=demo-1`.
   Vérifier que la réponse provient des tools et qu'une seconde question avec `demo-1` conserve le
   contexte; `demo-2` doit rester indépendant.
3. Demander un crédit ou un débit. Vérifier la réponse `confirmationRequired: true`, les paramètres
   présentés et l'absence de changement de solde avant confirmation.
4. Refuser avec
   `POST http://localhost:8083/chat/confirm` et le JSON
   `{"conversationId":"demo-1","confirmationId":"<id-retourné>","approved":false}`; le solde ne doit
   pas changer. Refaire une demande et l'approuver avec `approved: true`; l'opération ne doit se
   produire qu'une fois.
5. Sur Discord (avec `DISCORD_TOKEN` configuré et l'intent *Message Content* activé dans le portail
   Discord Developer), envoyer une demande de débit, vérifier que les boutons **Confirmer** /
   **Refuser** apparaissent, qu'un autre compte reçoit un refus éphémère, et que le clic de l'auteur
   exécute puis retire les boutons.
6. Redémarrer l'agent et vérifier que les sessions en mémoire sont perdues. Les tests automatisés
   mockent le modèle, JDA et les tools et n'appellent ni Groq, ni Discord, ni les services MCP.
