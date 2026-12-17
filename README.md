# Automated Exam Scheduling System (AESS)

SE302 Team 9, Section 2 — standalone Windows desktop application that
automatically generates and validates conflict-free exam timetables from
classroom and enrollment data.

---

## Requirements

| Tool | Version | Required For |
|------|---------|--------------|
| JDK | 21 | Build, test, `jpackage` |
| Maven | 3.9+ | Compile, test, package |
| Inno Setup | 6 (`ISCC.exe`) | Windows installer (`.exe`) |

---

## Build, Run & Package

```bash
# compile, run JUnit 5 tests, package into target/dist
mvn clean verify

# launch the JavaFX application in development mode
mvn javafx:run
```

### Build Windows Installer (64-bit)

Run the four-stage packaging script (`mvn clean verify` → `jpackage` app image
with bundled runtime → copy `docs/help` and `samples` → Inno Setup installer)
from the repository root in PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File installer\build-installer.ps1
```

* Output installer: `target/release/AESS-Setup-1.0.0.exe`
* Portable app image: `target/jpackage/AESS/AESS.exe`
* Offline Help manual: `docs/help/index.html` (bundled into `<install-dir>\docs\help\`)
* Sample input files: `samples/` (bundled into `<install-dir>\samples\`)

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
| `docs/help`, `installer`, `assets`, `samples` | Emre |

---

## Implementation Status

| Area | Status on `main` |
|---|---|
| `model`, `persistence`, `DataImporter` | Implemented |
| `ConstraintChecker`, `ValidationReport`, `Violation`, `util`, unit tests | Implemented |
| Offline Help (`docs/help`), icon (`assets`), sample data (`samples`), Windows installer (`installer`) | Implemented |
| `SchedulerEngine`, `RoomAssigner`, `ConflictGraphBuilder`, `RelaxationPolicy` | In progress (stubs on `main`) |
| `ui` controllers & FXML views | In progress (stubs on `main`) |

Methods that throw `UnsupportedOperationException("TODO")` are still under
development on feature branches.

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