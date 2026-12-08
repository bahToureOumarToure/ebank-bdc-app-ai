# ADR-002 — Contrôles de sécurité GitHub

- Statut : accepté
- Date : 2026-12-08

## Contexte

Le dépôt est public et sa branche par défaut est `dev`. Le scanner ciblé de l'API GitHub indique
que GitHub Advanced Security n'est pas activé pour ce dépôt; ce contrôle n'est donc pas utilisable
comme validation locale avant commit.

## Décision

Exécuter Gitleaks sur les PR, les pushes vers `dev`/`main` et chaque lundi, en récupérant tout
l'historique pour détecter les secrets qui auraient pu être commis auparavant. Ajouter Dependency
Review aux PR et CodeQL pour Java/Kotlin et TypeScript/JavaScript. Ces contrôles s'appuient sur les
workflows GitHub du dépôt public; aucune clé API ni licence Gitleaks n'est stockée dans les fichiers.
Dependabot ouvre ses mises à jour hebdomadaires vers `dev`.

## Conséquences

- Les vulnérabilités de dépendances élevées, les secrets détectés et les alertes CodeQL échouent
  dans les contrôles concernés.
- Les mises à jour automatiques restent dans le flux de revue normal via `dev`.
- Vérifier les résultats des premières exécutions. Si les fonctions CodeQL ou Dependency Review ne
  sont pas disponibles sur le dépôt, remplacer ces contrôles par `mvn org.owasp:dependency-check-maven:check`
  et `npm audit --audit-level=high`.
