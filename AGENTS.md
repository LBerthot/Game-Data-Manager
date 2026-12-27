# Conventions du projet

## Commits

- Messages préfixés par la version : `vU.X.Z - type: description` (voir VERSIONING.md)
- Ne JAMAIS ajouter de trailer `Generated with Devin` / `Co-Authored-By` — commits au nom de l'utilisateur uniquement
- Ne pas pusher sans demande explicite

## Code

- Concaténation de chaînes : `.concat()` (pas d'opérateur `+`)
- Java 21 preview, Lombok, JavaFX 21, Spring Data JPA
- Vérification : `mvn test` (307+ tests)
