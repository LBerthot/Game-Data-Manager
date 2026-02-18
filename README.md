# Game Data Manager

> Desktop application for managing, analyzing and visualizing video game data (researches, items, materials, resources, skills...)

![Java](https://img.shields.io/badge/Java-21-orange)
![JavaFX](https://img.shields.io/badge/JavaFX-21-blue)
![H2](https://img.shields.io/badge/Database-H2-green)
![License](https://img.shields.io/badge/License-MIT-yellow)

---

## Quick Start

### Prerequisites (REQUIS)
- **Java JDK 21** ou superieur — https://adoptium.net/
- **Apache Maven 3.8+** — https://maven.apache.org/download.cgi

### Premier lancement (build necessaire)
```bash
# Windows — Build + lancement automatique
build.bat
```

### Lancements suivants (sans rebuild)
```bash
# Windows — Lancement rapide (le JAR existe deja)
run.bat
```

### Commandes manuelles (si besoin)
```bash
# Build 
mvn package -DskipTests

# Lancement uniquement (si deja build)
java --enable-preview -jar target/game-data-manager-1.0.0.jar

# Build + lancement manuel
mvn package -DskipTests && java --enable-preview -jar target/game-data-manager-1.0.0.jar
```

---

## Ce qui est en place

### Gestion des donnees (CRUD complet)
- **Researches** — Recherches avec tiers, competences, prerequis
- **Items** — Objets lies aux recherches et materiaux
- **Materials** — Materiaux de craft avec tier et type de ressource
- **Resource Types** — Types de ressources (proprietes de base)
- **Skills** — Competences associees aux recherches

### Visualisation & Analyse
- **Tech Tree** — Vue interactive de l'arbre de technologies
- **Balancing Analysis** — Detection automatique des problemes :
  - Recherches isolees (sans prerequis ni items)
  - Items orphelins (non lies a une recherche)
  - Gaps de tier manquants
  - Violations de prerequis (tier superieur)
  - Ecart tier item/recherche > 1
  - Poids de recherche > 50

### Import / Export
- Export **JSON** — Sauvegarde complete des donnees
- Export **CSV** — Format tableur
- Import avec verification d'integrite

### Architecture technique
- **Java 21** avec preview features (var, records, pattern matching)
- **JavaFX 21** — Interface moderne avec themes clair/sombre
- **Spring Data JPA** — Repositories avec Hibernate
- **H2 Database** — Base embarquee fichier (mode offline)
- **Lombok** — Reduction du boilerplate
- **135 tests** — Couverture complete (unitaires + integration)

### Project Structure
```java
src/main/java/com/gamedata/
├── domain/
│   ├── entity/     # JPA entities
│   ├── dto/        # Data Transfer Objects
│   └── mapper/     # Entity <-> DTO conversion
├── persistence/
│   └── repository/ # Spring Data JPA repositories
├── service/        # Business logic (@Transactional)
└── ui/
    ├── views/      # Dashboard, CRUD views, TechTree, Analysis
    ├── dialogs/    # Edit dialogs
    └── components/ # Reusable UI components
```

---

## Ce qui est prevu

### Prochaines fonctionnalites

#### 1. Systeme de Caracteristiques (Characteristics)
- Entite **Characteristic** (FOR, AGI, INT, etc.)
- Liaison **Skill <-> Characteristic** avec poids (ex: Combat = FOR 60% + AGI 40%)
- Categories de competences (Survie, Craft, Combat, etc.)

#### 2. Systeme d'Aptitudes (Abilities)
- **Abilities** par competence — aptitudes debloquees aux niveaux 10, 20, ..., 100
- Limite de 10 aptitudes max par competence
- Niveaux multiples de 10 uniquement

#### 3. Systeme d'Actions & XP
- **SkillAction** — Actions associees a une competence
- **XP split** : 70% competence, 30% caracteristiques
- Distribution configurable des 30% entre les caracteristiques liees

#### 4. Ameliorations d'equilibrage
Nouveaux checks automatiques :
- Competence sans categorie
- Competence sans caracteristiques liees
- Somme des poids caracteristiques != 100%
- Competence sans aptitudes
- Competence avec < 10 aptitudes
- Action sans distribution XP
- Etc.

#### 5. Installeur Windows (.exe)
- JRE embarque (pas besoin d'installer Java)
- Installeur classique avec choix du repertoire
- Raccourcis menu Demarrer + bureau
- Mise a jour qui preserve les donnees utilisateur

---

## Testing

```bash
# Run all tests (135 tests)
mvn test
```

---

## Stack Technique

| Couche | Technologie |
|--------|-------------|
| Langage | Java 21 (LTS) |
| UI | JavaFX 21 |
| Persistance | H2 Database (fichier) |
| ORM | JPA / Hibernate |
| Repositories | Spring Data JPA |
| DI | Spring Core 6 |
| Build | Maven 3.8+ |
| Tests | JUnit 5 + Mockito + AssertJ |

### Pourquoi ce stack ?
- **Offline first** — Aucune connexion internet requise
- **Zero config** — Base H2 embarquee, pas d'installation externe
- **Desktop natif** — Performance native, pas de navigateur
- **Maintenable** — Architecture en couches, testable, clean code

---

## License

MIT License
