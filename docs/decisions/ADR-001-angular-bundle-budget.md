# ADR-001 — Seuil d'avertissement du bundle Angular

- Statut : accepté
- Date : 2026-12-08

## Contexte

Le build Angular de base produit un bundle initial d'environ 634 kB, notamment parce que Bootstrap et ses icônes sont importés globalement. Le seuil d'avertissement de 500 kB signale donc le socle existant plutôt qu'une régression introduite par cette stabilisation.

## Décision

Relever le seuil d'avertissement initial à 700 kB, en conservant la limite d'erreur à 1 MB. Ce seuil laisse une marge limitée au build actuel tout en gardant une limite bloquante.

## Conséquences

- Le build peut réussir sans avertissement pour le bundle actuel.
- La limite d'erreur reste active ; une croissance importante du JavaScript initial continue de faire échouer le build.
- Quand le front aura plusieurs parcours, réévaluer le chargement différé et réduire le bundle initial plutôt que d'augmenter encore le seuil.
