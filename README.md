# DevirLab

University project knowledge-sharing platform (CSE 305 Software Engineering, Agile / Scrum).

**Team:** Sena Yakıcılar (Product Owner) · Melisa Aslan (Scrum Master) · Melisa Taşçı (Development Team)
**Trello:** https://trello.com/b/rOfB7y90/devirlab

## Tech stack
Java 17 · Spring Boot 3.5 · Spring MVC + Thymeleaf · Spring Data JPA · H2 database · Spring Security · JUnit 5

## Run
```bash
mvn spring-boot:run                                    # http://localhost:8080
mvn spring-boot:run -Dspring-boot.run.profiles=dev     # same, plus the H2 console
mvn test                                               # run all JUnit tests
```
H2 console (dev profile only, from this computer only): http://localhost:8080/h2-console
(JDBC URL `jdbc:h2:file:./data/devirlab`, user `sa`, empty password). Never enable it on a shared server.

## Domain model classes in this branch (package `com.devirlab.domain`)
Class, attribute and association names are exactly the same as in the DevirLab domain model.
Only the classes needed for user and access control are included:

| Class | Used for |
|---|---|
| `User`, `UserRole` | registration, verification, login (US-01, US-02) |
| `Project`, `AcademicUnit`, `Category` | project information shown according to access rules (US-20). `Category` is the project type (Ders Projesi, Bitirme Projesi, ...) |
| `SupportProgram` | optional competition / support programs of a project (TEKNOFEST, TÜBİTAK 2209-A, ...), 0..* per project |
| `VisibilitySetting`, `VisibilityLevel` | PUBLIC / ADU_TEAM_ONLY / APPROVAL_REQUIRED (US-20) |
| `AccessRequest`, `RequestStatus` | approved access to APPROVAL_REQUIRED projects (US-20) |

The other domain classes (`Team`, `ExperienceRecord`, `ExternalResource`, `Bookmark`, `ResourceType`)
and the remaining `Project` associations are added by the related tasks.

## Team conventions (to merge easily)
- Do not rename domain classes/fields; use the names of the domain model when adding new ones.
- Each member puts feature code in their own package, e.g. `com.devirlab.auth`, `com.devirlab.project`, `com.devirlab.experience`.
- Commit messages start with the Trello task id, e.g. `TASK-07: ...`.
- Work on your own branch (`feature/<name>`) and open a pull request to `main`.
