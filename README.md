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

### Build Clean Source Archive

```powershell
powershell -ExecutionPolicy Bypass -File installer\create-source-zip.ps1
```

* Output installer: `target/release/AESS-Setup-1.0.0.exe`
* Portable app image: `target/jpackage/AESS/AESS.exe`
* Release source archive: `target/release/AESS-1.0.0-source.zip`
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

| Area | Status in this checkout |
|---|---|
| `model`, `persistence`, `DataImporter` | Implemented |
| `SchedulerEngine`, `RoomAssigner`, `ConflictGraphBuilder`, `RelaxationPolicy` | Implemented |
| `ConstraintChecker`, `ValidationReport`, `Violation`, `util` | Implemented |
| `ui` controllers, FXML views, 4 timetable views, Help viewer, comparison & availability | Implemented |
| Offline Help (`docs/help`), icon (`assets`), sample data (`samples`), Windows installer & release scripts (`installer`) | Implemented |
| Optional `ScheduleOptimizer` goals (OFR2) | Stubs (optional scope) |

---

## Verification and operating limits

Run `mvn clean verify` with JDK 21 and a graphical Windows session. The JavaFX tests open windows.
Use [the requirements matrix](docs/requirements-checklist.md) and [clean-machine procedure](docs/dep-checklist.md)
for acceptance. The Windows packaging scripts are the supported delivery path. Linux Nix dependency hashes are placeholders.

`MainController` publishes validated results to the four observing timetable views. `SchedulingInputs`
checks imported identities and period settings. `FxWork` runs file operations and filtering on workers while
the active dialog prevents competing edits. Generation and reopening use cancellable JavaFX tasks.
`TimetableFile` handles destinations. Save and CSV export use a temporary file beside the selected output
and require atomic replacement. Reserved log and preference paths do not imply automatic logging or autosaving.

Use a header in room and reference files. A partial import rereads retained paths.
OFR1 derives location from letters followed by at least two digits, using the first digit for the floor.
OFR2 stays disabled. Comparison enumerates course-to-slot placements up to the requested limit.
A cutoff leaves feasibility or coverage open. New JSON files store interval rules alongside slot flags.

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