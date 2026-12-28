# Convention de numérotation — U.X.Z

Format : `vU.X.Z` (tags git annotés). Inspiré du versioning du jeu, adapté à cet outil.

## Règles de bump

| Digit | Signification | Quand bumper |
|-------|---------------|--------------|
| **U** | Chantier majeur | **Ouverture** d'un chantier structurel (versioning, refonte import/export…). Marque le début d'une « ère ». |
| **X** | Update mineure | Itération complétée, ou changement visible/structurel au-delà d'un simple fix. |
| **Z** | Fix | Commit **exclusivement** correctif. |

Bumper un digit remet les suivants à zéro (`2.1.1` → X bump → `2.2.0`).

## Messages de commit

Chaque message est préfixé par la version : `vU.X.Z - type: description`.

La version est celle que le commit **introduit** s'il bumper (ex : un fix qui crée la 2.2.1 porte `v2.2.1 - fix: …`), sinon celle de l'ère en cours (ex : un `docs:` dans l'ère 2.2.1 porte `v2.2.1 - docs: …` même sans bump).

## Correspondance avec les types de commit

| Type de commit | Niveau |
|---|---|
| `feat:` (grosse feature) / `refactor:` majeur | X |
| `fix:` | Z |
| `docs:`, `chore:`, `test:` seuls | pas de bump |

Le U n'est pas lié à un commit : il est **symbolique** — il marque l'ouverture du chantier et n'a pas nécessairement de tag propre.

## Quand tagger

- **Versions majeures uniquement** (complétion d'un chantier / état release) — les incréments X et Z restent traceables par les préfixes de commit, inutile de les taguer.
- Tags annotés : `git tag -a v2.0.0 <sha> -m "..."`.
- Ne pas squash-merger une branche portant des tags, sinon ils disparaissent de l'historique de `main`.

## Historique des versions

| Version | Commit | Contenu |
|---------|--------|---------|
| v1.0.0 | `17b8ea0` | Gestion des capacités — base 1.0 |
| v2.0.0 | *(symbolique)* | Ouverture du chantier versioning |
| v2.1.0 | `c62bb4c` | Itération 0 — corrections de bugs et refactor préparatoire |
| v2.2.0 | `f8e11ff` | Itération 1 — fondations versioning, migration Core 1.0 *(le message du commit porte par erreur le titre de l'itération 0)* |
| v2.2.1 | `e14b554` | Fix backfill `modified_since_parent` et drop d'index H2 hexadécimal |
