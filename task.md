# Refonte Versioning — Packages & Versions (snapshot full-copy)

## Modèle validé

- **Stockage par rows** — toutes les versions coexistent dans les tables métier ; chaque row liée à sa `DataVersion` par une vraie relation JPA. Pas de payload/blobs.
- **Full copy** — créer une version = copier les rows de la version parent (nouvelles IDs + lignée). Créer un package = copier les rows des versions dont il dépend.
- **Version auto-suffisante** — la vue d'une version = ses propres rows uniquement. Pas d'union, pas de duplication à l'affichage.
- **No-propagation** — éditer une version in-place n'affecte qu'elle. Propagation future via opération "resync".
- **Provenance** — `originId` + `originVersionId` (source immédiate) ; résolution transitive de la chaîne pour le badge ultime (ex: "Core 1.0" sur une copie dans un mod).
- **Flag iso** — `modifiedSinceParent` : `false` à la copie, `true` à la première édition. Base des futurs diff/resync.
- **Contexte actif** — une seule version à la fois, persisté en base (pas de `java.util.prefs`).
- **Édition** — dernière version du package = éditable d'office ; les autres = activation persistante avec dialog de confirmation.
- **Suppression version** — bloquée si forks enfants OU dépendants ; dernière version d'un package non-core ⇒ supprime le package (confirmation explicite) ; Core jamais supprimable.
- **Dépendances** — au niveau version, multiples, détection de cycle transitive.
- **Unicité** — `(version_id, code)` sur les 8 entités à code (au lieu de global).
- **Branche `feature/versioning`** — supprimée, repart de zéro.

## Contexte technique

- **Stack** — Java 21 (preview), JavaFX 21, Spring Core 6 + Spring Data JPA 3.2 (Hibernate), H2 fichier `jdbc:h2:file:./data/gamedata` (HikariCP), Lombok, Maven
- **Architecture** — `com.gamedata` : `config/` (AppConfig @ComponentScan, JpaConfig DataSource/EMF/tx, SpringContext holder statique), `domain/` (entity/, dto/ records, mapper/EntityMapper), `persistence/repository/` (Spring Data), `service/` (@Transactional), `ui/` (MainView = sidebar + vues ; dialogs/ ; components/ ; vues implémentent `RefreshableView` pour le refresh)
- **Boot** — `GameDataManagerApp.init()` → `SpringContext.initialize()` (AnnotationConfigApplicationContext) ; `start()` → MainView ; le service de migration versioning se branche au démarrage Spring (après EMF, avant UI)
- **Schéma** — `hbm2ddl.auto=update` dans `JpaConfig` : ajoute colonnes/tables mais ne supprime JAMAIS les contraintes uniques existantes → drop manuel requis dans la migration
- **module-info.java** — présent ; entités dans `com.gamedata.domain.entity` : pas de changement de module attendu sauf nouveau package
- **Commandes** — build : `mvn package -DskipTests` ; run : `run.bat` (ou `build and run.bat`) ; tests : `mvn test` (287 tests, doivent rester verts)

## Exigences transverses (clean code, non négociable)

- **Responsabilité unique** — la logique versioning vit dans les services de versioning ; les services métier délèguent (contexte, stamping, gardes) ; aucune logique versioning dans l'UI.
- **Immutabilité de la provenance** — `versionId`, `originId`, `originVersionId`, `modifiedSinceParent` jamais réécrits après création (stamping à la création uniquement, JAMAIS sur update).
- **Pas d'état caché** — contexte en base ; pas de Preferences, pas de singleton mutable, pas de cache manuel (relations JPA + join fetch suffisent).
- **Pas de SQL natif** hors service de migration.
- **Filtrage explicite** — repositories prennent `versionId` en paramètre ; pas de `@Where` global magique.
- **Méthodes courtes, nommage explicite, constantes** pour tout littéral métier ; DTOs en records ; conventions projet (`var`, Builder, `@Slf4j`, `@RequiredArgsConstructor`).
- **Tests** — chaque règle testée (unitaire + intégration H2) ; les 287 tests existants restent verts.

---

## Itération 0 — Corrections & refactor préparatoires ✅ TERMINÉE

Audit du code existant réalisé avant la refonte (branche `feature/versioning` recréée depuis `main`). Objectif : corriger les bugs confirmés et réduire la surface dupliquée AVANT d'y greffer le versioning.

**Statut :** implémentée, tests verts (294/294), test manuel validé par l'utilisateur — **reste le commit à faire** (changements unstaged sur `feature/versioning`).

**Bugs confirmés**
- [x] `Research.unlockedItems` : cascade retiré — suppression d'une recherche = **délier** les items (`research_id` → null), items conservés. Idem `ResourceType.materials` (même cascade destructrice, corrigée pareil)
- [x] `CharacteristicService.findAll` : `linkedSkillCount` réel via `findAllWithLinkedSkills` + compteurs actions/abilities via 2 requêtes `COUNT` groupées (`countActionsPerCharacteristic`, `countPerCharacteristic`) — fin du N+1
- [x] `AbilityService.findById` (et pairs) : `findByIdWithRelations` — plus d'accès lazy hors session
- [x] `tierModifier` : défaut unifié **1.1** (`DEFAULT_TIER_MODIFIER`, `DEFAULT_BASE_XP`, `DEFAULT_USAGE_FREQUENCY`, `MIN/MAX_TIER_MODIFIER` dans l'entité)
- [x] `ItemService`/`ResearchService` : référence inconnue → `IllegalArgumentException` (résolution bulk `findAllById` + vérif d'exhaustivité) ; cycle de prérequis transitif détecté (`validateNoPrerequisiteCycle`, BFS — utilitaire réutilisable pour les dépendances de versions)
- [x] `importFromJson` : `@Transactional` — import atomique
- [x] `jpackage` : staging dir `target/jpackage-input` + `<input>` explicite ; `target/dist` corrompu purgé (`Directory.Delete` + préfixe `\\?\`)
- [x] `DashboardView.refresh` : `log.error` au lieu du catch muet ; tiers materials 1-6
- [x] Double `save()` + `entityManager.flush()` (Skill, SkillAction) → sync de collection par diff

**Extractions**
- [x] `AbstractCrudView<T>` : 8 vues migrées (Characteristic, ResourceType, Skill, Material, Research, Item, Ability, Action) — hooks prêts pour badges provenance et gardes d'édition
- [x] `CodeUniquenessChecker` : debounce + `Platform.runLater`, remplace `new Thread` par frappe (6 dialogs migrés)
- [x] `SkillActionDialog`, `AbilityDialog` extraits dans `ui/dialogs/`
- [x] `TableColumns` : colonnes + cellule couleur partagées
- [x] `AnalysisView` : `ChartFactory` (12 charts factorisés) + `IssueTypeColors` (mapping type→couleur côté UI, l'enum du service reste pur) ; `BalancingService` réécrit (constantes, checks en mémoire sur listes déjà chargées, enum mortes retirées)
- [x] Nommage explicite au passage (`createXColumn`, fin des `getDtoStringTableColumn`)
- [x] Bonus : `MainView` lazy-load des vues + `ExportImportBar` (menu File) enfin monté avec refresh post-import

**Hygiène transverse**
- [x] `@Transactional(readOnly = true)` sur toutes les lectures ; `safeLazy*` supprimé (fetchs explicites)
- [x] `validateCodeUnique` dans les 8 services

**Tests** — 294 verts (+7 nouveaux : déliage items/prérequis/materials, cycle direct+transitif, refs inconnues material/resourceType, compteurs groupés).

**✅ Test manuel** — validé par l'utilisateur avant commit
1. CRUD complet sur chaque vue → aucune régression
2. Supprimer une recherche qui débloque des items → items conservés, research vidé
3. Vue Characteristics → "Linked Skills" > 0 là où attendu
4. Créer une action → tierModifier affiche 1.1, cohérent partout
5. Import JSON volontairement cassé → rien de persisté
6. `mvn test` vert

---

## Itération 1 — Fondations & migration ✅ (code terminé, vérif manuelle en cours)

**Entités & schéma**
- [x] `PackageType` (enum) : CORE, DLC, MOD
- [x] `DataPackage` : id, code (unique), name, type, description, createdAt
- [x] `DataVersion` : id, package (FK), versionCode, versionNumber, description, parentVersion (FK nullable), activated, createdAt ; unique `(package, versionCode)`
- [x] `VersionDependency` : version (FK), dependsOnVersion (FK), reason ; unique `(version, dependsOnVersion)`
- [x] Sur les 10 tables métier (skills, characteristics, abilities, skill_actions, skill_characteristic_links, action_characteristic_distributions, researches, items, materials, resource_types) : `version_id` (FK, nullable au schéma car hbm2ddl ne peut pas ajouter NOT NULL sur table peuplée — backfill + stamping garantissent l'invariant), `origin_id`, `origin_version_id`, `modified_since_parent` — via mapped superclass `VersionedEntity`
- [x] Unicité `(version_id, code)` sur Skill, Item, Material, Research, ResourceType, Characteristic, Ability, SkillAction
- [x] Table `app_context` (active_version_id) — une seule row

**Migration (service au démarrage, avant UI)**
- [x] Supprimer la branche `feature/versioning` (recréée propre depuis main)
- [x] Drop des contraintes uniques globales via métadonnées JDBC dans `VersioningMigrationService` (`hbm2ddl.auto=update` ne les supprime pas ; gère le nommage H2 `<constraint>_INDEX_<n>`) + contraintes composites créées par hbm2ddl
- [x] Backfill `version_id` des rows existantes → Core 1.0 ; création Core 1.0 si absente ; initialisation `app_context`
- [x] Base neuve : bootstrap Core 1.0 vide + contexte (idempotent)

**Intégration CRUD existant**
- [x] Stamping à la création uniquement (`VersionContextService.stampNew` + `markModifiedSinceParent()` sur update)
- [x] Repositories : filtrage explicite par `versionId` (`findByCodeAndVersionId`, queries JPQL annotées)
- [x] DTOs : provenance via relations JPA (champs `version`/`originId`/`originVersionId` sur l'entité — badges UI en itération 3)
- [x] Validations d'unicité per-version dans les 8 services

**Tests** ✅ — 307 verts : migration (base peuplée → Core 1.0, drop contrainte legacy, idempotence), bootstrap (base neuve, contexte existant préservé), unicité per-version (même code 2 versions OK / même version refusée), stamping create-only, immutabilité provenance, `markModifiedSinceParent`.

**✅ Test manuel**
1. Lancer avec la base existante → toutes les données visibles, rattachées à Core 1.0
2. CRUD complet sur chaque vue → aucune régression
3. Créer deux skills de même code → refusé ; `mvn test` vert

---

## Itération 2 — Cycle de vie des versions ✅ (code terminé, vérif manuelle en cours)

**Services**
- [x] `create(parent, code, description)` : copie complète des rows du parent (toutes tables), remap des références internes (item.materialIds/researchId/resourceTypeIds, research.skillId/prerequisiteIds, material.resourceTypeId, ability.skillId, skillAction.skillId, links, distributions), `originId`/`originVersionId` = source, `modifiedSinceParent=false`, versionNumber auto
- [x] Fork : création depuis n'importe quelle version du même package (parent au choix, défaut = dernière du package)
- [x] Activation : toggle persistant + règle (dernière version du package = éditable sans activation) + enforcement `assertActiveVersionEditable` dans les 8 services CRUD
- [x] Suppression : règles forks/dépendants/package (cf. modèle validé) + auto-switch du contexte vers le parent quand la version active est supprimée
- [x] `ContextService` : switch persisté, `isEditable`, infos contexte

**UI minimale**
- [x] Combo contexte dans la toolbar (package • version) + badge (`ContextBar`) + bouton suppression avec confirmation
- [x] Dialog "Nouvelle version" (parent prérempli, code, description) + switch auto vers la version créée
- [x] Dialog de confirmation d'activation sur version non-dernière
- [x] Refresh global des vues au switch + boutons Add/Edit/Delete désactivés en lecture seule (`ActionBar`)

**Tests** ✅ — copie/remap (toutes références), fork, activation, suppression (règles), switch : 11 tests d'intégration lifecycle + 10 tests contexte + 3 tests de garde. 330 tests verts au total.

**✅ Test manuel**
1. Créer Core 1.1 → copie conforme de 1.0
2. Switcher 1.0 ↔ 1.1 → toutes les vues suivent
3. Modifier une row dans 1.1 → 1.0 intacte
4. Activer 1.0 (confirmation) → correction possible puis désactivation
5. Supprimer 1.1 → ok ; tenter de supprimer 1.0 (a un enfant) → refusé

---

## Itération 3 — Packages & dépendances

**Statut : implémentée — tests verts (345), en attente de validation manuelle**

- [x] `DataPackageService` : create (code unique, type, versions dont il dépend), update, liste
- [x] Création package : copie des rows de chaque version dépendante (origin = version source) + enregistrement des `VersionDependency` — multi-sources ordonnées, premier-déclaré-gagnant, Core obligatoire en couche basse, conflits détectés et confirmés
- [x] Dépendances : add/remove avec détection de cycle transitive + priorité persistée (insertion avant la couche Core) ; retrait de la couche Core bloqué
- [x] Vue "Versions" (sidebar) : arbre packages → versions ; actions (nouvelle version, fork, activer, supprimer, gérer dépendances) ; états visibles (activée, dernière, lecture seule) ; double-clic = switch
- [x] Dialog "Nouveau package" (type, dépendances multiples ordonnées)
- [x] Suppression package non-core avec confirmation explicite
- [x] Fix purge : bulk deletes JPQL/natifs — le cascade JPA n'était pas fiable (ordonnancement intra-flush + resurrection cascade-persist)

**Tests** — copie multi-dépendances, cycle, suppression package/version, cohérence de l'arbre.

**✅ Test manuel**
1. Créer Mod M (type MOD, deps = Core 1.0) → contient la copie des datas core
2. Créer un item dans Mod M → appartient à Mod M 1.0
3. Créer Mod N dépendant de Mod M 1.0 → copie en cascade
4. Dépendance cyclique → refusée
5. Supprimer Mod N (dernière version) → confirmation "supprime le package" → disparaît ; Core impossible à supprimer

---

## Itération 4 — Provenance & gardes d'intégrité

- [ ] Badge provenance par row : résolution transitive de la chaîne origin → "Core 1.0" sur une copie dans un mod
- [ ] Colonne/badge discret dans chaque tableau
- [ ] Bannière d'état : version active, éditable ou activation requise
- [ ] Garde édition : rows d'autres versions non éditables (service + UI désactivée)
- [ ] Garde suppression : row référencée par une autre version → bloquée, message listant les références

**Tests** — résolution transitive, gardes édition/suppression.

**✅ Test manuel**
1. Dans Mod M : les rows copiées affichent "Core 1.0"
2. Tenter d'éditer une row core depuis Mod M → refus (UI + service)
3. Supprimer un matériau core utilisé par un item mod → bloqué avec la liste

---

## Itération 5 — Export/Import d'une version

- [ ] Export JSON d'une version : métadonnées (package, version, dépendances) + rows de la version
- [ ] Import : si package+version existent → écrasement (wipe + insert, références internes cohérentes) ; sinon création
- [ ] Intégration au menu File existant

**Tests** — round-trip export/import, écrasement, cohérence des références.

**✅ Test manuel**
1. Exporter Mod M 1.0 → JSON
2. Supprimer le package, réimporter le JSON → identique
3. Réimporter par-dessus l'existant → écrasement propre

---

## Itérations ultérieures (à détailler plus tard)

- **Retarget de dépendance** — changer Core 1.0 → Core 1.1 pour un mod, remap des références via `originId`
- **Resync** — propager un fix d'une version parent vers ses copies non modifiées (`modifiedSinceParent=false`)
- **Diff entre deux versions** — ajoutés/modifiés/supprimés (via `originId` + `modifiedSinceParent`)

## Hors scope

- Merge de versions, multi-sélection de contexte, propagation live des éditions
