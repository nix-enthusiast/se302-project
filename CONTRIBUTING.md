# Contributing to AESS

This guide defines the Git workflow, Java coding standards, architectural rules,
and issue-reporting conventions agreed upon by **SE302 Team 9** for the
**Automated Exam Scheduling System (AESS)**.

---

## 1. Git & Pull Request Workflow

1. **Never push directly to `main`.** All changes must enter `main` through a
   Pull Request (PR).
2. **One branch per atomic task:**
    * New functionality or documentation: `feature/<owner>-<short-topic>`
    * Bug fixes: `fix/<owner>-<short-topic>`
3. **Keep commits small and descriptive:** Use short, imperative English commit
   messages (e.g., `Add classroom file parser`, `Fix daily exam cap check`).
4. **PR requirements before merge:**
    * `mvn clean verify` passes locally with no failing tests.
    * At least one other team member reviews and approves the PR.
    * Do not commit generated build artifacts (`target/`, `.exe` installers, or
      IDE metadata).
5. **Public API stability:** Never change a public class name, package, or
   method signature specified in the Design Document (Sections 4–5) without
   notifying the whole team first.
6. **Trello & TPS tracking:** Once a PR is merged, record the task row (with the
   GitHub commit URL) in the Task Point System (TPS) spreadsheet and move the
   corresponding Trello card to **Done**.

---

## 2. Java Coding Standards

* **Target runtime:** Java 21 (LTS) and JavaFX 21 under root package
  `edu.ieu.se302.examscheduler`.
* **Indentation & encoding:** 4 spaces (no tabs), UTF-8 file encoding.
* **Naming conventions:**
    * Classes and interfaces: `UpperCamelCase` (e.g., `SchedulerEngine`)
    * Methods and variables: `lowerCamelCase` (e.g., `assignSlot`)
    * Constants: `UPPER_SNAKE_CASE` (e.g., `MAX_EXAMS_PER_DAY`)
    * Packages: lowercase (e.g., `edu.ieu.se302.examscheduler.service`)
* **Comments & Javadoc:**
    * Add Javadoc comments to public classes and public methods.
    * Include a concise one-line comment above non-trivial helper functions
      explaining their purpose.
* **English-only user-facing text (NFR1):** All UI labels, dialog titles,
  validation errors, CSV headings, and Help content must be in English. Store
  shared UI/error strings in `util.Messages`.

---

## 3. Architectural Layer Rules (Design Document Section 4.1)

Dependencies must point strictly in one direction:

| Layer (Package) | Allowed Dependencies |
|---|---|
| `model` | `util` only (no JavaFX, no file I/O) |
| `persistence` | `model`, `util` only (sole layer touching the file system) |
| `service` | `model`, `persistence`, `util` |
| `ui` | `service`, `model`, `util` (reaches `ScheduleRepository` only for Save/Export after `ConstraintChecker.validate()`; never calls parsers directly) |
| `util` | None |

Violating layer boundaries (e.g., a UI controller calling a parser directly or
mutating schedule validity outside `ConstraintChecker`) must be flagged during
PR review.

---

## 4. Testing & Bug Reporting

* **Unit tests:** Place JUnit 5 tests under `src/test/java` mirroring the
  production package structure. Run `mvn clean verify` before opening a PR.
* **GitHub Issues:** Report every bug using the repository bug-report template
  (`.github/ISSUE_TEMPLATE/bug_report.md`) and include:
    1. Steps to reproduce
    2. Expected result
    3. Actual result
    4. Screenshot, error dialog text, or console output
    5. Severity / priority