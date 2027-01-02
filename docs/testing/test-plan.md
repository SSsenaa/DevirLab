# Test plan: DevirLab (Sprint 3 / MVP)

Prepared by: Melisa Taşçı · Date: 02.01.2027 · Applies to: the version tagged `v1.0`

## 1. Purpose

This plan describes how the DevirLab MVP is tested before delivery: what is tested, on which levels,
with which tools and in which environment, who is responsible, and when a test or the whole product counts as passed.

## 2. Scope

### In scope

| Area | Stories |
|---|---|
| Users and accounts | US-01 registration and verification, US-02 login and logout, US-03 profile |
| Teams | US-04, US-05, US-11 |
| Project management | US-06 to US-14 (create and edit projects, classification, keywords, resources, cover image) |
| Experience record | US-15 to US-18 |
| Visibility and access | US-19 visibility settings, US-20 access control, US-21 to US-23 access requests |
| Browsing | US-24 project details, US-25 search, US-26 filtering |
| Bookmarks | US-27 save a project, US-28 saved projects list |
| Non-functional | NFT-01 response time, NFT-02 security |

### Out of scope

- Sending real e-mails: the application runs without a mail server (demo mode) and shows the verification
  link on the page instead.
- Browsers other than Google Chrome, and mobile devices.
- Load and stress tests with many users, and tests on a hosting server.
- Stories that are not part of the MVP.

## 3. Test levels

| Level | What is tested | How | Where |
|---|---|---|---|
| Unit | One class with business logic (services, controllers, form classes) | JUnit 5; dependencies such as repositories, services and file storage are replaced with Mockito test doubles. Valid input, invalid input and boundary values are covered. | `src/test/java`, classes ending in `Test` / `Tests` / `UnitTest` |
| Integration | Controllers, services, security and the database working together | Spring Boot test with MockMvc and an in-memory H2 database | `src/test/java`, classes ending in `Test` / `Tests` |
| System | The complete, running application through the browser, against the acceptance criteria | Selenium WebDriver; each MVP story has at least one successful and one unsuccessful scenario | `src/test/java/com/devirlab/e2e`, classes ending in `IT` |
| Non-functional | Response time and security with measurable criteria | Selenium WebDriver; the measured values are printed to the console | `ResponseTimeIT`, `SecurityIT` |

## 4. Tools

| Tool | Use |
|---|---|
| JUnit 5 | Unit and integration tests |
| Mockito | Test doubles for repositories, services and file storage |
| Spring Boot Test, MockMvc | Requests to controllers without a browser, security checks |
| Selenium WebDriver 4 | Automated system and non-functional tests in Google Chrome |
| Maven Surefire / Failsafe | `mvn test` runs the JUnit tests; `mvn verify` runs the JUnit and the Selenium tests |
| H2 (in-memory) | A fresh test database for every test run |
| GitHub, Trello | Code review before merging (one teammate approves every pull request); sprint task tracking |

## 5. Test environment

| Item | Value |
|---|---|
| Operating system | Windows 11 |
| Java | Project built for Java 17; tests run in Eclipse with a newer JDK (Java 25) |
| Framework | Spring Boot 3.5.16 |
| Database | H2 in-memory (`jdbc:h2:mem:devirlab-test`), created empty for each run |
| Browser | Google Chrome 159, headless, window size 1400 × 1000, Turkish language (`-Dheadless=false` shows the browser) |
| Application | Started by the test on a random free port, in demo mode |
| Test data | Created by each test (users with `@stu.adu.edu.tr` addresses, projects) and by the built-in example collection |

## 6. Responsible team members

| Team member | Responsibilities |
|---|---|
| Melisa Aslan | Selenium setup (`BaseSeleniumIT`, `SignedInSeleniumIT`); tests for teams, experience record, project details, search and filtering (US-04, US-05, US-15 to US-18, US-24, US-25, US-26); ST-01 to ST-12, ST-30, ST-31; defects DEF-A.. |
| Sena Yakıcılar | Tests for the profile and project management (US-03, US-06 to US-14); ST-13 to ST-21; defects DEF-S.. |
| Melisa Taşçı | System tests for user and access control (US-01, US-02, US-19, US-20); ST-22 to ST-29; non-functional tests NFT-01 and NFT-02; this test plan; README test section |

Every pull request is reviewed and approved by one other team member before it is merged into `main`.

## 7. Test case identifiers

| Prefix | Meaning |
|---|---|
| ST-nn | System test case (Selenium), written in the format ID, story, steps and test data, expected result, actual result, status |
| NFT-nn | Non-functional test |
| DEF-S.., DEF-A.. | Defect found by Sena Yakıcılar or Melisa Aslan |

## 8. Pass/fail criteria

### A single test

- **Passed:** every check (assertion) of the test holds.
- **Failed:** at least one check does not hold, or the test stops with an error.

### Non-functional criteria

| ID | Requirement | Passed when |
|---|---|---|
| NFT-01 | Response time | Each of the pages login, home, project detail, my projects and access requests is fully loaded in the browser in under 2000 ms, in each of 5 loads after one warm-up load |
| NFT-02 | Security | 6 of 6 pages for signed-in users send a visitor to the login page; a page cannot be opened again after logout; no password is stored as plain text (only BCrypt hashes) |

### The product (exit criteria for `v1.0`)

The version can be tagged `v1.0` when all of the following hold:

1. `mvn verify` ends with BUILD SUCCESS: all JUnit and all Selenium tests pass.
2. Each MVP story has at least one successful and one unsuccessful system test.
3. NFT-01 and NFT-02 meet their criteria.
4. No defect with severity High is open.
5. Each defect in the defect report has a status and, if fixed, the fix commit.

### Defect severity

| Severity | Meaning |
|---|---|
| High | A main function fails or cannot be used |
| Medium | A function gives a wrong result |
| Low | A small or rare problem |

## 9. How to run the tests

```
mvn test      # JUnit tests only
mvn verify    # JUnit tests and Selenium tests (Google Chrome must be installed)
```

In Eclipse: right-click the project → Run As → Maven build… → Goals: `verify` → Run.
The results are written to `target/surefire-reports` (JUnit) and `target/failsafe-reports` (Selenium).
