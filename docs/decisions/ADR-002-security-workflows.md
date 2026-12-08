# ADR-002 — Contrôles de sécurité GitHub

- Statut : accepté
- Date : 2026-12-08

## Contexte

Le dépôt est public et sa branche par défaut est `dev`. L'API de scan indique que GitHub Advanced
Security n'est pas activé, et l'action Dependency Review reçoit `403 Forbidden` sur l'API du graphe
de dépendances. Les règles GitHub sont administrées par le propriétaire du dépôt.

## Décision

Exécuter Gitleaks sur les PR, les pushes vers `dev`/`main` et chaque lundi, en récupérant tout
l'historique pour détecter les secrets qui auraient pu être commis auparavant. Pour les PR,
remplacer Dependency Review, indisponible, par OWASP Dependency-Check pour Maven et `npm audit`
pour npm. Exécuter CodeQL sur Java/Kotlin et TypeScript/JavaScript; ignorer explicitement la
langue JavaScript lorsqu'aucun fichier source n'existe dans la branche. Dependabot ouvre ses mises
à jour hebdomadaires vers `dev`.

## Conséquences

- Les vulnérabilités Maven avec CVSS ≥ 7, les vulnérabilités npm élevées, les secrets détectés et
  les alertes CodeQL échouent dans les contrôles concernés.
- Les mises à jour automatiques restent dans le flux de revue normal via `dev`.
- Vérifier les résultats des premières exécutions. Si les fonctions CodeQL ou Dependency Review ne
  sont pas disponibles sur le dépôt, remplacer ces contrôles par `mvn org.owasp:dependency-check-maven:check`
  et `npm audit --audit-level=high`.
