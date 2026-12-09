# Automated Exam Scheduling System (AESS)

SE302 Team 9, Section 2 — desktop application that automatically generates
conflict-free exam timetables from classroom and enrolment data.

---

## Requirements

| Tool | Version |
|------|---------|
| JDK  | 21      |
| Maven | 3.9+   |

---

## Build & Run

```bash
# compile, run tests, package
mvn clean verify

# launch the JavaFX application
mvn javafx:run
```

---

## Package / Owner Table

| Package / Area | Owner |
|---|---|
| `model` | Fatih |
| `persistence` | Fatih |
| `service` — `DataImporter` | Fatih |
| `service` — `ConflictGraphBuilder`, `SchedulerEngine`, `RoomAssigner`, `RelaxationPolicy` | Hüseyin |
| `service` — `ConstraintChecker`, `ScheduleOptimizer` | Deniz |
| `ui` | Sepehr |
| `util` | Deniz |
| `docs/help`, `installer` | Emre |

---

## Implementation Status

Methods that throw `UnsupportedOperationException("TODO")` are **not yet
implemented**. Only the skeletons / stubs are present at this stage.

---

## Working Rules

1. **Never push directly to `main`.**
2. One branch per task, named `feature/<name>-<topic>` or `fix/<name>-<topic>`.
3. Every PR must be reviewed by another team member **and** `mvn clean verify`
   must pass before merging.
4. Never change a public method signature that appears in the Design Document
   without informing the whole group first.
5. Bugs go into **GitHub Issues** using the bug-report template.
6. Write short, imperative commit messages (e.g. `Add classroom parser`).
7. When a Trello card is done, add the **TPS** row with the commit URL to
   the card before archiving it.
