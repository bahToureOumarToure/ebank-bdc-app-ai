# Workflow de livraison & CI/CD — Ebank BDC App (v2)

> Document de référence pour l'agent (rôles **DevOps / QA / Lead**) et pour le propriétaire.
> Objectif : **chaque morceau de code est vérifié automatiquement, lisible, et ne peut pas casser
> ce qui marche déjà.**
>
> ⚠️ Versions des actions GitHub : chaque `@VERIFIER` doit être remplacé par la **dernière version
> majeure** de l'action, vérifiée au moment de l'écriture (page *Releases* de l'action ou
> `gh api repos/<owner>/<action>/releases/latest --jq .tag_name`). Ne jamais inventer une version.

---

## 1. Principes

1. **Rien n'arrive sur `dev` ou `main` sans PR.** Pas de push direct, pas de force-push.
2. **Chaque PR passe des portes de qualité (« quality gates ») automatiques.** Rouge = pas de merge.
3. **`dev` = intégration** (on assemble et on vérifie). **`main` = stable** (ce qui est livré).
4. **Le CD ne part que de `main`.** Le merge `dev → main` *est* l'acte de livraison.
5. **Aucun secret dans le code, les logs ou la CI.** Les tests n'appellent jamais Groq/Discord.
6. **Tests déterministes** : aucun test ne dépend d'un service lancé à la main
   (doubles de test, Testcontainers, WireMock).
7. **Petites PR** (< ~400 lignes utiles), un seul sujet, titre Conventional Commits.

---

## 2. Branches

```
main  ●───────────────────────────●─────────────────●   (stable, tags v0.1.0, v0.2.0…)
       \                         ↑ PR release       ↑ PR release
dev     ●──●──●──●──●──●──●──────●──●──●──●──●──────●   (intégration)
           ↑  ↑     ↑     ↑         ↑
feature/*  PR PR    PR    PR        PR                  (1 sujet = 1 branche = 1 PR)

hotfix/*   depuis main → PR vers main, puis report dans dev (PR main → dev)
```

| Branche | Créée depuis | PR vers | Type de merge | Qui merge |
|---|---|---|---|---|
| `feature/<scope>-<sujet>` | `dev` | `dev` | **Squash** (1 commit propre par PR) | toi |
| `dev` | `main` (une fois) | `main` | **Merge commit** (garde l'historique de la release) | toi |
| `hotfix/<sujet>` | `main` | `main` puis `dev` | Squash | toi |

Nommage : `feature/account-dto`, `feature/agent-session-memory`, `fix/gateway-cors`, `chore/parent-pom`.

---

## 3. Les portes de qualité (du poste local jusqu'à la livraison)

| Porte | Quand | Où | Ce qui est vérifié | Bloquant |
|---|---|---|---|---|
| **G0 Local** | avant chaque push | poste / agent | `mvn -pl <module> -am verify` (format, tests, couverture), `npm run lint && npm test` si front, pas de secret | oui (règle agent) |
| **G1 PR → dev** | chaque PR / chaque push sur la PR | GitHub Actions | `pr-checks` (titre, gabarit), `ci` (modules modifiés + front), `security` (secrets, dépendances, analyse statique) | **oui** (ruleset `dev`) |
| **G2 Intégration dev** | chaque push sur `dev` + chaque nuit | GitHub Actions | `ci` complet (tous modules) + `e2e` : toute la stack en `docker compose`, tests API via la gateway + tests UI Playwright | oui pour la release |
| **G3 Release dev → main** | PR `dev → main` | GitHub Actions + toi | G1 + G2 verts, **smoke test manuel 10 min** (check-list du rapport), version | **oui** (ruleset `main`) |
| **G4 Livraison** | merge sur `main` | GitHub Actions | `cd` : images Docker → ghcr.io, tag SemVer, GitHub Release | — |

**Automatique vs manuel** : G0 à G2 sont 100 % automatiques. Seul G3 garde un contrôle humain
court (UX Angular, comportement de l'agent IA, cohérence globale).

---

## 4. Fichiers à créer dans le dépôt

```
.github/
  workflows/
    pr-checks.yml        G1 – titre + gabarit
    ci.yml               G1/G2 – build, tests, couverture (backend + front)
    security.yml         G1 – secrets, dépendances, analyse statique (+ hebdo)
    e2e.yml              G2 – stack complète + tests bout en bout (push dev + nuit + PR vers main)
    cd.yml               G4 – images Docker + release (push main)
  dependabot.yml
  pull_request_template.md
  CODEOWNERS
docker-compose.yml       (phase E, requis par e2e.yml)
docker-compose.e2e.yml   (surcharge : agent IA sur faux modèle, pas de clé)
e2e/                     tests bout en bout (API + Playwright)
```

### 4.1 `pr-checks.yml`
```yaml
name: PR checks
on:
  pull_request:
    types: [opened, edited, synchronize, reopened]
    branches: [dev, main]
permissions:
  pull-requests: read
jobs:
  semantic-title:
    runs-on: ubuntu-latest
    steps:
      # le titre devient le message du commit squashé → il doit être propre
      - uses: amannn/action-semantic-pull-request@VERIFIER
        env:
          GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
        with:
          types: |
            feat
            fix
            refactor
            test
            docs
            chore
            ci
            build
            perf
            release
          scopes: |
            account
            customer
            agent
            gateway
            discovery
            config
            front
            infra
            security
            deps
            release
  template:
    runs-on: ubuntu-latest
    steps:
      # refuse une PR sans section "Comment tester"
      - name: Vérifier le gabarit
        env:
          BODY: ${{ github.event.pull_request.body }}
        run: |
          echo "$BODY" | grep -q "## Comment tester" || { echo "Section 'Comment tester' manquante"; exit 1; }
```

### 4.2 `ci.yml`
```yaml
name: CI
on:
  pull_request:
    branches: [dev, main]
  push:
    branches: [dev, main]
concurrency:
  group: ci-${{ github.workflow }}-${{ github.ref }}
  cancel-in-progress: true
permissions:
  contents: read

jobs:
  changes:
    # détecte les modules modifiés pour ne builder que le nécessaire sur une PR
    runs-on: ubuntu-latest
    outputs:
      modules: ${{ steps.set.outputs.modules }}
      front: ${{ steps.filter.outputs.front }}
    steps:
      - uses: actions/checkout@VERIFIER
      - uses: dorny/paths-filter@VERIFIER
        id: filter
        with:
          filters: |
            shared: ['pom.xml', '.github/**']
            account-service: ['account-service/**']
            customer-service: ['customer-service/**']
            ebank-ai-agent: ['ebank-ai-agent/**']
            discovery-service: ['discovery-service/**']
            api-gateway-service: ['api-gateway-service/**']
            config-service: ['config-service/**']
            front: ['angular-front/**']
      - id: set
        # push sur dev/main, ou pom parent/CI modifiés → tous les modules ; sinon seulement les modifiés
        env:
          CHANGES: ${{ steps.filter.outputs.changes }}
        run: |
          ALL='["account-service","customer-service","ebank-ai-agent","discovery-service","api-gateway-service"]'
          if [ "${{ github.event_name }}" = "push" ] || [ "${{ steps.filter.outputs.shared }}" = "true" ]; then
            echo "modules=$ALL" >> "$GITHUB_OUTPUT"
          else
            echo "modules=$(echo "$CHANGES" | jq -c 'map(select(. != "front" and . != "shared"))')" >> "$GITHUB_OUTPUT"
          fi

  backend:
    needs: changes
    if: needs.changes.outputs.modules != '[]'
    runs-on: ubuntu-latest
    strategy:
      fail-fast: false
      matrix:
        module: ${{ fromJSON(needs.changes.outputs.modules) }}
    steps:
      - uses: actions/checkout@VERIFIER
      - uses: actions/setup-java@VERIFIER
        with:
          distribution: temurin
          java-version: '21'
          cache: maven
      # verify = compile + spotless:check + tests (Surefire) + tests d'intégration (Failsafe) + jacoco:check
      - run: mvn -B -ntp -pl ${{ matrix.module }} -am verify
      - uses: actions/upload-artifact@VERIFIER
        if: always()
        with:
          name: reports-${{ matrix.module }}
          path: |
            ${{ matrix.module }}/target/surefire-reports
            ${{ matrix.module }}/target/failsafe-reports
            ${{ matrix.module }}/target/site/jacoco

  frontend:
    needs: changes
    if: needs.changes.outputs.front == 'true' || github.event_name == 'push'
    runs-on: ubuntu-latest
    defaults:
      run:
        working-directory: angular-front
    steps:
      - uses: actions/checkout@VERIFIER
      - uses: actions/setup-node@VERIFIER
        with:
          node-version: 'lts/*'
          cache: npm
          cache-dependency-path: angular-front/package-lock.json
      - run: npm ci
      - run: npm run lint
      - run: npm test -- --watch=false
      - run: npm run build

  ci-ok:
    # SEUL check CI à rendre obligatoire : il agrège les autres (jobs "skipped" = OK)
    if: always()
    needs: [changes, backend, frontend]
    runs-on: ubuntu-latest
    steps:
      - run: |
          if [ "${{ contains(needs.*.result, 'failure') || contains(needs.*.result, 'cancelled') }}" = "true" ]; then
            echo "Un job requis a échoué"; exit 1
          fi
```
> L'agent doit **tester** la détection de modules (PR touchant un seul module, PR touchant le pom
> parent, push sur dev) et ajuster si besoin. Les noms de dossiers supposent le renommage
> `account-service` / `customer-service` (plan, étape 1).

### 4.3 `security.yml`
```yaml
name: Security
on:
  pull_request:
    branches: [dev, main]
  push:
    branches: [dev, main]
  schedule:
    - cron: '0 3 * * 1'   # chaque lundi 03:00 UTC
permissions:
  contents: read
  security-events: write
  pull-requests: read
jobs:
  gitleaks:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@VERIFIER
        with:
          fetch-depth: 0          # tout l'historique : un secret peut dormir dans un vieux commit
      - uses: gitleaks/gitleaks-action@VERIFIER
        env:
          GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
  dependency-review:
    if: github.event_name == 'pull_request'
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@VERIFIER
      - uses: actions/dependency-review-action@VERIFIER
        with:
          fail-on-severity: high
  codeql:
    runs-on: ubuntu-latest
    strategy:
      matrix:
        language: [java-kotlin, javascript-typescript]
    steps:
      - uses: actions/checkout@VERIFIER
      - uses: actions/setup-java@VERIFIER
        if: matrix.language == 'java-kotlin'
        with: { distribution: temurin, java-version: '21', cache: maven }
      - uses: github/codeql-action/init@VERIFIER
        with:
          languages: ${{ matrix.language }}
          build-mode: ${{ matrix.language == 'java-kotlin' && 'manual' || 'none' }}
      - if: matrix.language == 'java-kotlin'
        run: mvn -B -ntp -DskipTests compile
      - uses: github/codeql-action/analyze@VERIFIER
```
> ⚠️ `dependency-review` et CodeQL sur un dépôt **privé** demandent GitHub Advanced Security (payant).
> Sinon : dépôt public (projet portfolio), ou remplacement par `mvn org.owasp:dependency-check-maven:check`
> + `npm audit --audit-level=high`. L'agent vérifie, choisit et le note dans un ADR.

### 4.4 `e2e.yml` (à activer quand `docker-compose.yml` existe — phase E)
```yaml
name: E2E
on:
  push:
    branches: [dev]
  pull_request:
    branches: [main]          # toute release est testée de bout en bout
  schedule:
    - cron: '0 2 * * *'       # chaque nuit (sur la branche par défaut = dev)
  workflow_dispatch:
permissions:
  contents: read
jobs:
  e2e:
    runs-on: ubuntu-latest
    timeout-minutes: 30
    steps:
      - uses: actions/checkout@VERIFIER
      - uses: actions/setup-java@VERIFIER
        with: { distribution: temurin, java-version: '21', cache: maven }
      - run: mvn -B -ntp -DskipTests package
      # surcharge e2e : agent IA branché sur un faux modèle, aucune clé
      - run: docker compose -f docker-compose.yml -f docker-compose.e2e.yml up -d --build --wait
      - uses: actions/setup-node@VERIFIER
        with: { node-version: 'lts/*' }
      - working-directory: e2e
        run: npm ci && npx playwright install --with-deps chromium && npx playwright test
      - if: failure()
        run: docker compose logs > e2e-logs.txt
      - uses: actions/upload-artifact@VERIFIER
        if: always()
        with:
          name: e2e-report
          path: |
            e2e/playwright-report
            e2e-logs.txt
      - if: always()
        run: docker compose down -v
```
Scénarios E2E minimum :
- Eureka liste tous les services.
- Via la gateway (8888) : `GET /api/customers`, `GET /api/accounts`.
- Création client → ouverture compte → crédit → débit → solde attendu ; débit > solde → **422**.
- (phase C) l'utilisateur A ne voit pas les comptes de B → **403**.
- UI : la page « Mes comptes » affiche les données.
- Chat agent (faux modèle) : l'agent demande une confirmation avant un débit.

### 4.5 `cd.yml`
```yaml
name: CD
on:
  push:
    branches: [main]
  workflow_dispatch:
permissions:
  contents: write     # tag + release
  packages: write     # push vers ghcr.io
jobs:
  images:
    runs-on: ubuntu-latest
    strategy:
      matrix:
        service: [account-service, customer-service, ebank-ai-agent, discovery-service, api-gateway-service, angular-front]
    steps:
      - uses: actions/checkout@VERIFIER
      - uses: docker/setup-buildx-action@VERIFIER
      - uses: docker/login-action@VERIFIER
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}
      - id: meta
        uses: docker/metadata-action@VERIFIER
        with:
          images: ghcr.io/${{ github.repository_owner }}/ebank-${{ matrix.service }}
          tags: |
            type=sha
            type=raw,value=latest
      - uses: docker/build-push-action@VERIFIER
        with:
          context: ${{ matrix.service }}
          push: true
          tags: ${{ steps.meta.outputs.tags }}
          cache-from: type=gha
          cache-to: type=gha,mode=max
  release:
    needs: images
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@VERIFIER
        with: { fetch-depth: 0 }
      # version SemVer + notes générées depuis les titres Conventional Commits :
      # release-please, ou tag + `gh release create vX.Y.Z --generate-notes`. Choix → ADR.
      - run: echo "À implémenter par l'agent (cf. ADR release)"
```
Dockerfiles : multi-stage, base JRE 21, utilisateur non-root, `HEALTHCHECK` sur `/actuator/health`,
aucun secret dans l'image (variables d'environnement au démarrage).
Pas encore de déploiement sur un serveur : le livrable = des images versionnées prêtes à déployer.

### 4.6 `dependabot.yml`
```yaml
version: 2
updates:
  - package-ecosystem: maven
    directory: /
    schedule: { interval: weekly }
    target-branch: dev          # les mises à jour passent aussi par dev
    groups:
      spring: { patterns: ["org.springframework*"] }
  - package-ecosystem: npm
    directory: /angular-front
    schedule: { interval: weekly }
    target-branch: dev
    groups:
      angular: { patterns: ["@angular*"] }
  - package-ecosystem: github-actions
    directory: /
    schedule: { interval: weekly }
    target-branch: dev
```

### 4.7 `pull_request_template.md`
```markdown
## Objectif
<!-- 1 phrase -->

## Changements
- `fichier` → pourquoi

## Comment tester
<!-- commandes exactes, URL, requête GraphQL/curl, résultat attendu -->

## Tests ajoutés
- `NomDuTest` → ce qu'il prouve

## Concept à retenir
<!-- 2-3 lignes, niveau entretien -->

## Checklist
- [ ] `mvn verify` vert sur les modules touchés (et `npm test` si front)
- [ ] aucun secret, aucune entité JPA exposée, erreurs en ProblemDetail
- [ ] lignes modifiées commentées « pourquoi »
- [ ] PR ciblant `dev` (sauf release/hotfix)
```

### 4.8 `CODEOWNERS`
```
*  @bahToureOumarToure
```

---

## 5. Configuration Maven requise (pom parent)

- **Surefire** : tests unitaires `*Test`. **Failsafe** : tests d'intégration `*IT` (Testcontainers).
- **JaCoCo** : `prepare-agent` → `report` → `check` (≥ 70 % des lignes sur `**/service/**`, exclusions
  `dto`, `config`, `*Application`). On monte le seuil, on ne le baisse jamais pour passer.
- **Spotless** (google-java-format) : `check` dans `verify` ; `mvn spotless:apply` en local.
- **Enforcer** : Java 21, Maven ≥ 3.9, convergence des dépendances.
- **protobuf-maven-plugin** : **uniquement** dans le module qui possède des `.proto` (sinon le build échoue).
- Profil de test (`src/test/resources/application-test.properties`) : coupe Eureka, Config Server et
  les clients MCP (`spring.ai.mcp.client.enabled=false`) ; le `ChatModel` est mocké.

---

## 6. Réglages GitHub (par le propriétaire — l'agent ne peut pas)

1. **Créer `dev`** depuis la branche la plus à jour, puis *Settings → General → Default branch* = `dev`.
2. *Settings → General → Pull Requests* : ✅ Squash merging, ✅ Merge commits, ❌ Rebase merging,
   ✅ Automatically delete head branches.
3. *Settings → Rules → Rulesets* : **`protect-dev`** (cible `dev`) **et `protect-main`** (cible `main`) :
   - ✅ Restrict deletions ✅ Block force pushes
   - ✅ Require a pull request before merging (approbations : 0 tant que tu es seul) + Require conversation resolution
   - ✅ Require status checks to pass : `ci-ok`, `semantic-title`, `template`, `gitleaks`
     (+ `dependency-review` / CodeQL s'ils sont disponibles ; + `e2e` sur `protect-main` en phase E)
     + Require branches to be up to date
   - Les checks n'apparaissent dans la liste qu'**après leur premier passage** : les ajouter après la 1re PR CI.
   - ⚠️ Dépôt privé + compte gratuit : les rulesets peuvent être « non appliqués ». Alternative : dépôt
     public (projet portfolio, secrets déjà retirés) ou discipline stricte.
4. *Settings → Code security* : Dependabot alerts + security updates, Secret scanning + Push protection.
5. *Settings → Actions → General* : Workflow permissions = **Read repository contents** par défaut.

---

## 7. Phase 0 — Stabilisation (AVANT tout le reste ; issue du rapport du 2026-12-08)

Une CI sur un build déjà rouge ne sert à rien. PR `chore(build): stabilize build` vers `dev` qui :

1. **JDK 21** partout : `maven.compiler.release=21` ; Enforcer échoue avec un message clair si le JDK
   n'est pas 21 ; README indique `JAVA_HOME` → JDK 21.
2. **protobuf** : retirer `protobuf-maven-plugin` (et le starter gRPC) des modules sans `.proto`
   (`account-client`, `customer-Service`). Réintroduit à l'étape gRPC avec `account.proto`.
3. **ebank-ai-agent** : profil de test qui désactive les clients MCP et mocke le `ChatModel`,
   pour que `contextLoads` ne dépende plus des services locaux.
4. **angular-front** : tests corrigés (`provideRouter([])`, `provideHttpClient()` +
   `provideHttpClientTesting()` / `HttpTestingController` au lieu d'appeler la gateway réelle) ;
   budget initial ajusté ou bundle allégé (lazy loading), décision en ADR.
5. **`.idea/`** : `git rm -r --cached .idea` + `.idea/` dans `.gitignore` ; supprimer le fichier
   `gitignore` sans point.
6. **PR #1** : la recibler vers `dev` (elle vise `main` aujourd'hui).

**Critère de sortie** : `mvn -B verify` vert sur **tous** les modules avec JDK 21, `npm test` et
`npm run build` verts. Ensuite seulement : pom parent → workflows (§4) → reste du plan.

---

## 8. Règles pour l'agent

- Toujours partir de `dev`, PR vers `dev`. **Jamais** de PR vers `main` (c'est la release du propriétaire).
- G0 avant chaque push ; une PR rouge n'est jamais « prête » (draft + explication).
- Ne jamais désactiver/supprimer un test, ni baisser un seuil, pour obtenir du vert.
- Tests IA : `ChatModel` mocké ; test réel Groq seulement si `GROQ_API_KEY` présent, jamais en CI.
- Toute décision non couverte → ADR dans `docs/decisions/` + mention dans le rapport.
- Le rapport liste : les PR (statut des checks), l'ordre de merge dans `dev`, la check-list du smoke test G3.

## 9. Release `dev → main` (par le propriétaire)

1. Toutes les PR de la phase mergées dans `dev`, `CI` + `E2E` verts sur `dev`.
2. Smoke test G3 (10 min) avec la check-list du rapport.
3. PR `dev → main` titrée `release: v0.X.0 — <phase>`, description = liste des PR incluses.
4. Merge (merge commit) → `cd.yml` : images + tag + GitHub Release.
5. Hotfix : `hotfix/*` depuis `main` → PR vers `main` → puis PR `main → dev` pour resynchroniser.

## 10. Ordre de mise en place

1. Phase 0 (stabilisation) → PR vers `dev`
2. pom parent (Surefire/Failsafe/JaCoCo/Spotless/Enforcer) → PR
3. `pr-checks.yml` + `ci.yml` + gabarit de PR + CODEOWNERS → PR (cette PR se vérifie elle-même)
4. `security.yml` + `dependabot.yml` → PR
5. Le propriétaire active les rulesets avec les checks devenus visibles
6. Suite du plan fonctionnel (phases A → E) ; `e2e.yml` + `cd.yml` + Dockerfiles en phase E
