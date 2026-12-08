# ADR-002 — Contrôles de sécurité GitHub

- Statut : accepté
- Date : 2026-12-08

## Contexte

Le dépôt est public et sa branche par défaut est `dev`. L'API de scan indique que GitHub Advanced Security n'est pas activé, et l'action Dependency Review reçoit `403 Forbidden` sur l'API du graphe
de dépendances. Le scan Maven Dependency-Check échoue aussi sans clé NVD. Les règles GitHub sont
administrées par le propriétaire du dépôt.

## Décision

Exécuter Gitleaks sur les PR, les pushes vers `dev`/`main` et chaque lundi, en récupérant tout
l'historique pour détecter les secrets qui auraient pu être commis auparavant. Remplacer Dependency
Review et Dependency-Check par le scan PR OSV, qui ne nécessite pas de clé, et garder `npm audit`
pour les lockfiles présents. Exécuter CodeQL sur Java/Kotlin et TypeScript/JavaScript sans compilation;
ignorer explicitement une langue lorsqu'aucun fichier source correspondant n'existe dans la branche.
Le mode sans compilation évite le niveau Java 27 encore présent sur `dev`; le mode manuel sera réévalué
après stabilisation du POM. Dependabot ouvre ses mises à jour hebdomadaires vers `dev`.

## Conséquences

- Les nouvelles vulnérabilités OSV, les vulnérabilités npm élevées, les secrets détectés et les
  alertes CodeQL échouent dans les contrôles concernés.
- Les mises à jour automatiques restent dans le flux de revue normal via `dev`.
- Vérifier les résultats des premières exécutions. Si le propriétaire active le graphe de dépendances,
  Dependency Review pourra remplacer le scan OSV; Maven Dependency-Check reste une option si une clé NVD
  est ajoutée aux secrets du dépôt.
