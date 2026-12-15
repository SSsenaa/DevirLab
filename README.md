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

## Sprint 1 features (all merged into `main`)
| User story | What works | Package |
|---|---|---|
| US-01, US-02 | Registration with an ADÜ email, email verification, login/logout, sessions | `auth`, `config` |
| US-06, US-07, US-09, US-10 | Create, list and edit own projects; faculty, project type, support programs, keywords | `project` |
| US-15, US-17, US-18 | Experience record: process, methods, challenges, lessons, recommendations, continuation points | `experience` |
| US-19 | Owner sets the visibility level | `visibility` |
| US-20 | Access control by visibility level and verification status; home gallery | `access`, `web` |
| US-04, US-05, US-11 | Teams: create a team, add/remove members, link a project to one of your teams | `team`, `project` |

**ADU_TEAM_ONLY:** only the owner and the project's team see the project. Members of the linked team (and the owner) read the project and its experience
record without an access request; everyone else does not see it. The level can be chosen only after the
project is linked to a team. Team members also read the team's APPROVAL_REQUIRED projects without a request.

**Opening screen:** the application opens with the login page (with a link to registration). A visitor who is not
logged in reaches the home gallery only with "Giriş yapmadan göz at"; this choice is kept for the browser session.

In development there is no mail server: the verification link is shown on the page and written to the log.

## Domain model classes (package `com.devirlab.domain`)
Class, attribute and association names are exactly the same as in the DevirLab domain model.

| Class | Used for |
|---|---|
| `User`, `UserRole` | registration, verification, login (US-01, US-02) |
| `Project` | project information, owner, dates, keywords, support programs (US-06, US-07, US-10) |
| `AcademicUnit`, `Category` | ADÜ faculty and project type (Ders Projesi, Bitirme Projesi, ...) (US-09) |
| `ExperienceRecord` | one experience record per project (US-15, US-17, US-18) |
| `VisibilitySetting`, `VisibilityLevel` | PUBLIC / ADU_TEAM_ONLY / APPROVAL_REQUIRED (US-19, US-20) |
| `AccessRequest`, `RequestStatus` | approved access to APPROVAL_REQUIRED projects (US-20; request workflow in Sprint 2) |
| `Team` | teamId, teamName, createdDate; membership with `User` (1..* ↔ 0..*), Team 0..1 develops Project (US-04, US-05, US-11) |

Not added yet (Sprint 2 and later): `ExternalResource`, `Bookmark`, `ResourceType`.

## Team conventions (to merge easily)
- Do not rename domain classes/fields; use the names of the domain model when adding new ones.
- Each member puts feature code in their own package, e.g. `com.devirlab.auth`, `com.devirlab.project`, `com.devirlab.experience`.
- Commit messages start with the Trello task id, e.g. `TASK-07: ...`.
- Work on your own branch (`feature/<name>`) and open a pull request to `main`.
