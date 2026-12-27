# Game Data Manager

> Desktop application for managing, analyzing and visualizing video game data (researches, items, materials, resources, skills...)

![Java](https://img.shields.io/badge/Java-25-orange)
![JavaFX](https://img.shields.io/badge/JavaFX-27-blue)
![H2](https://img.shields.io/badge/Database-H2%202.5.252-green)
![License](https://img.shields.io/badge/License-MIT-yellow)

---

## Quick Start

### Prerequisites (REQUIS)
- **Java JDK 25** ou superieur — https://adoptium.net/
- **Apache Maven 3.8+** — https://maven.apache.org/download.cgi

### Premier lancement (build necessaire)
```bash
# Windows — Build + lancement automatique
"build and run.bat"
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
java -jar target/game-data-manager-1.0.0.jar

# Build + lancement manuel
mvn package -DskipTests && java -jar target/game-data-manager-1.0.0.jar
```

---

## Ce qui est en place

### Gestion des donnees (CRUD complet)
- **Researches** — Recherches avec tiers, competences, prerequis
- **Items** — Objets lies aux recherches et materiaux
- **Materials** — Materiaux de craft avec tier et type de ressource
- **Resource Types** — Types de ressources (proprietes de base)
- **Skills** — Competences associees aux recherches, avec categories
- **Characteristics** — Caracteristiques (FOR, AGI, INT, etc.) liees aux competences
- **Abilities** — Aptitudes debloquees par competence aux niveaux 10, 20, ..., 100
- **Skill Actions** — Actions associees aux competences avec distribution XP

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
- **Java 25 (LTS)** — records, pattern matching et APIs modernes
- **JavaFX 27** — Interface moderne avec themes clair/sombre
- **Spring Data JPA** — Repositories avec Hibernate
- **H2 Database** — Base embarquee fichier (mode offline)
- **Lombok** — Reduction du boilerplate
- **287 tests** — Couverture complete (unitaires + integration)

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

#### 1. Systeme de Versioning des Donnees
- **Categorisation** — Distinction visuelle des sources de donnees :
  - **Core** — Donnees du jeu de base
  - **Mod "Nom"** — Modifications communautaires
- **Versionning progressif** — Evolution matrice (ex: Core 1.0 → Core 1.1 → Core 1.2)
- **Visualisation** — Filtres et indicateurs de provenance des donnees dans l'interface

#### 2. Installeur Windows (.exe)
- JRE embarque (pas besoin d'installer Java)
- Installeur classique avec choix du repertoire
- Raccourcis menu Demarrer + bureau
- Mise a jour qui preserve les donnees utilisateur

---

## Testing

```bash
# Run all tests (287 tests)
mvn test
```

---

## Stack Technique

| Couche | Technologie |
|--------|-------------|
| Langage | Java 25 (LTS) |
| UI | JavaFX 27.0.1.1 |
| Persistance | H2 Database 2.5.252 (fichier) |
| ORM | JPA / Hibernate 7.4.18 |
| Repositories | Spring Data JPA 4.2.1 |
| DI | Spring Framework 7.1.1 |
| Build | Maven 3.8+ |
| Tests | JUnit 6 + Mockito + AssertJ |

### Pourquoi ce stack ?
- **Offline first** — Aucune connexion internet requise
- **Zero config** — Base H2 embarquee, pas d'installation externe
- **Desktop natif** — Performance native, pas de navigateur
- **Maintenable** — Architecture en couches, testable, clean code

---

## License

MIT License
