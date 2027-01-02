# DevirLab

University project knowledge-sharing platform (CSE 305 Software Engineering, Agile / Scrum).

**Team:** Sena Yakıcılar (Product Owner) · Melisa Aslan (Scrum Master) · Melisa Taşçı (Development Team)
**Trello:** https://trello.com/b/rOfB7y90/devirlab

## Tech stack
Java 17 · Spring Boot 3.5 · Spring MVC + Thymeleaf · Spring Data JPA · H2 database · Spring Security · JUnit 5

## Installation
**Requirements:** JDK 17 or newer, Maven 3.9 or newer (Eclipse IDE for Java Developers already includes Maven),
and Google Chrome for the Selenium tests. No database server is needed: H2 is included.

1. Get the code:
   ```bash
   git clone https://github.com/SSsenaa/DevirLab.git
   cd DevirLab
   ```
2. Build the application (this also runs the JUnit tests):
   ```bash
   mvn package
   ```
3. Start it, then open http://localhost:8080 and register with an `adu.edu.tr` address:
   ```bash
   java -jar target/devirlab-0.1.0-SNAPSHOT.jar
   ```
   The data is kept in the `data` folder next to where the application is started.
   The file name of the jar follows the version in `pom.xml`.
   If `java` is not recognized, install a JDK (17 or newer), or start the application from Eclipse as below.
   Stop it with Ctrl+C.

**With Eclipse:** File → Import → Maven → Existing Maven Projects → choose the `DevirLab` folder → Finish.
Then right-click `DevirLabApplication` (`src/main/java/com/devirlab`) → Run As → Java Application.

## Run
```bash
mvn spring-boot:run                                    # http://localhost:8080
mvn spring-boot:run -Dspring-boot.run.profiles=dev     # same, plus the H2 console
mvn test                                               # run all JUnit tests
mvn verify                                             # JUnit tests + Selenium system tests (needs Google Chrome)
mvn verify -Dheadless=false                            # same, with a visible browser (for the demo video)
```
H2 console (dev profile only, from this computer only): http://localhost:8080/h2-console
(JDBC URL `jdbc:h2:file:./data/devirlab`, user `sa`, empty password). Never enable it on a shared server.

## Testing
| Command | What runs |
|---|---|
| `mvn test` | JUnit 5 unit and integration tests (Mockito test doubles, MockMvc, in-memory H2 database) |
| `mvn verify` | The JUnit tests, then the Selenium system tests and the non-functional tests |
| `mvn verify -Dheadless=false` | The same with a visible Chrome window |

- Google Chrome must be installed for `mvn verify`. Selenium downloads the matching ChromeDriver on the first run, so that run needs an internet connection.
- The tests start the application themselves on a free port with an empty in-memory database; the real data in `data` is not touched.
- In Eclipse: right-click the project → Run As → Maven build… → Goals: `verify` → Run.
- Results: `target/surefire-reports` (JUnit) and `target/failsafe-reports` (Selenium).

Where the tests are:

| Kind | Location | Names |
|---|---|---|
| Unit and integration tests | `src/test/java/com/devirlab/...` | classes ending in `Test`, `Tests` or `UnitTest` |
| Selenium system tests | `src/test/java/com/devirlab/e2e` | classes ending in `IT`; test cases ST-01 to ST-31 |
| Non-functional tests | `src/test/java/com/devirlab/e2e` | `ResponseTimeIT` (NFT-01), `SecurityIT` (NFT-02) |

Test documents are in `docs/testing`: the test plan (`test-plan.md`) and the test records of the team members.

## App installation
Open the running app at http://localhost:8080 in Chrome or Edge and choose Install DevirLab.
For installation on a phone, serve the app over HTTPS and use Install app or Add to Home Screen.
The app requires a connection to the Spring Boot server. The launch screen offers login and registration.
Direct archive links still apply the Sprint 1 visitor rules.

## Sprint 1 features (all merged into `main`)
| User story | What works | Package |
|---|---|---|
| US-01, US-02 | Registration with an ADÜ email, email verification, login/logout, sessions | `auth`, `config` |
| US-06, US-07, US-09, US-10 | Create, list and edit own projects; faculty, project type, support programs, keywords | `project` |
| US-08 | Optional cover image upload (JPG/PNG, at most 5 MB, stored in `data/covers`); the DevirLab emblem is the default | `project` |
| US-15, US-17, US-18 | Experience record: process, methods, challenges, lessons, recommendations, continuation points | `experience` |
| US-19 | Owner sets the visibility level | `visibility` |
| US-20 | Access control by visibility level and verification status; home gallery | `access`, `web` |
| US-12 | The owner selects at most one verified academic advisor, who reads the project without an access request | `project`, `access` |
| US-03 | Users view and edit their profile: full name, and the optional academic title for advisors | `web` |
| US-04, US-05, US-11 | Teams: create a team, add/remove members, link a project to one of your teams | `team`, `project` |

**ADU_TEAM_ONLY:** only the owner, the project's team and its academic advisor see the project. Members of the linked team (and the owner and advisor) read the project and its experience
record without an access request; everyone else does not see it. The level can be chosen only after the
project is linked to a team. Team members also read the team's APPROVAL_REQUIRED projects without a request.

## Profiles (US-03)
Every verified user can choose **Profili düzenle** in the account menu (top right) and change their full name. Academic advisors can also add, change or clear their optional academic title; students can set their student status. Everyone can change their password there after entering the current one. The student or graduate label is self-reported and does not change project permissions. The verified university email stays on the account as its stable identity. Students can also change their login email. After the student enters their current password and confirms a new address, only that address works for sign-in. The same steps can restore the original university address.

Demo mode shows an activation button during registration and displays the email change code in the requesting session. This does not verify mailbox ownership. For real verification, configure SMTP and set `devirlab.verification.show-link-on-page=false`. Email change codes expire after ten minutes or five incorrect attempts.

## Domain model classes (package `com.devirlab.domain`)
Class, attribute and association names are exactly the same as in the DevirLab domain model.

| Class | Used for |
|---|---|
| `User`, `UserRole` | registration, verification, login (US-01, US-02) |
| `Project` | project information, owner, dates, keywords, support programs, advisor (US-06, US-07, US-10, US-12) |
| `AcademicUnit`, `Category` | ADÜ faculty and project type (Ders Projesi, Bitirme Projesi, ...) (US-09) |
| `ExperienceRecord` | one experience record per project (US-15, US-17, US-18) |
| `VisibilitySetting`, `VisibilityLevel` | PUBLIC / ADU_TEAM_ONLY / APPROVAL_REQUIRED (US-19, US-20) |
| `AccessRequest`, `RequestStatus` | approved access to APPROVAL_REQUIRED projects (US-20; request workflow in Sprint 2) |
| `Team` | teamId, teamName, createdDate; membership with `User` (1..* ↔ 0..*), Team 0..1 develops Project (US-04, US-05, US-11) |
| `Bookmark` | a project saved by a user, with its savedDate; at most one per user and project (US-27) |
| `ExternalResource`, `ResourceType` | links of a project: title, URL and type GITHUB_REPOSITORY / DEMO / DOCUMENTATION / OTHER (US-13, US-14) |

## Team conventions (to merge easily)
- Do not rename domain classes/fields; use the names of the domain model when adding new ones.
- Each member puts feature code in their own package, e.g. `com.devirlab.auth`, `com.devirlab.project`, `com.devirlab.experience`.
- Commit messages start with the Trello task id, e.g. `TASK-07: ...`.
- Work on your own branch (`feature/<name>`) and open a pull request to `main`.
