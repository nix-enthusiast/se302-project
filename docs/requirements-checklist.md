# Requirements Checklist — Milestone 3

> **Legend:** Owner is taken from the README package/owner table and class-level
> Javadoc `Owner:` tags.  Status is **Done** when implementation and unit tests
> are merged into `main`; **In progress** when implementation exists but integration
> is pending; **Not started** otherwise.
>
> **Rule-ID mapping (submitted SRS):**
> - **FR8** — course scheduled exactly once; exam only in available slots; room
>   capacity respected, room used by one exam per slot, every enrolled student
>   placed in exactly one room.
> - **FR9** — student conflicts: no two exams in the same slot; no exams in
>   consecutive slots on the same day; at most two exams per day.
> - **OFR1** — same building block and floor option.

---

## Functional Requirements (FR)

| ID | Short description | Owner | Implementing classes | Proving test | Status |
|---|---|---|---|---|---|
| FR1 | Import classroom data from a semicolon-delimited text file | Fatih | `ClassroomFileParser`, `DataImporter` | `EndToEndTest` | Done |
| FR2 | Import student enrolment data from a text file | Fatih | `EnrollmentFileParser`, `DataImporter` | `EndToEndTest` | Done |
| FR3 | Import student and course reference lists | Fatih | `ReferenceListParser`, `DataImporter` | `EndToEndTest` | Done |
| FR4 | All-or-nothing import: reject all files if any one fails; keep previous data | Fatih | `DataImporter` | `EndToEndTest#invalidClassroomFile_throwsFileFormatException_andPreviousDataKept` | Done |
| FR5 | Generate a conflict-free exam timetable via backtracking | Hüseyin | `SchedulerEngine`, `ConflictGraphBuilder` | `EndToEndTest#feasibleData_tenDays_producesValidTimetable` | Done |
| FR6 | Assign classrooms to exams respecting seat capacity | Hüseyin | `RoomAssigner` | `EndToEndTest`, `RoomAssignerTest` | Done |
| FR7 | Detect and report proven infeasibility before full search | Hüseyin | `SchedulerEngine#preCheck`, `FeasibilityReport` | `EndToEndTest#feasibleData_fiveDays_producesNoValidTimetable` | Done |
| FR8 | Course scheduled exactly once; exams only in available slots; room capacity, room exclusivity, one room per student | Deniz | `ConstraintChecker`, `Violation`, `ValidationReport`, `Messages` | `ConstraintCheckerTest` | Done |
| FR9 | No student has two exams in the same slot, consecutive slots, or more than two exams per day | Deniz | `ConstraintChecker`, `Violation`, `ValidationReport`, `Messages` | `ConstraintCheckerTest` | Done |
| FR10 | Save a valid timetable to a JSON file and reload it | Fatih | `ScheduleRepository` | `EndToEndTest#saveAndReload_producesSameSchedule` | Done |

---

## Non-Functional Requirements (NFR)

| ID | Short description | Owner | Implementing classes | Proving test | Status |
|---|---|---|---|---|---|
| NFR1 | Search must complete or be cancellable within a reasonable time limit | Hüseyin | `SchedulerEngine` (cancellation via `BooleanSupplier`, maxSearchNodes=100k, maxSearchTime=30 s) | `SchedulerEngineTest` | Done |
| NFR2 | Application must run on Windows 10/11 with JDK 21 | All | Build config (`pom.xml`, `AppPaths`) | `AppPathsTest` | Done |
| NFR3 | All user-facing strings must be in English | Deniz | `Messages` | `MessagesTest` | Done |

---

## Optional / Extended Functional Requirements (OFR)

| ID | Short description | Owner | Implementing classes | Proving test | Status |
|---|---|---|---|---|---|
| OFR1 | Rooms assigned to one exam must all be in the same building block and floor (when option enabled) | Deniz | `ConstraintChecker`, `Classroom#isSameBlockAndFloor`, `Messages` | `ConstraintCheckerTest` | Done |
| OFR2 | Assign scheduling priorities to courses | Fatih / Hüseyin | `Course#getPriority`, `PriorityOrderGoal` | — | Not started (PriorityOrderGoal is a stub) |
| OFR3 | Export timetable to CSV for spreadsheet import | Fatih | `ScheduleRepository#exportToCsv` | — | Done |
| OFR5 | Display timetable in four views (classroom, student, course, day) with auto-refresh | Deniz | `ClassroomViewController`, `StudentViewController`, `CourseViewController`, `DayViewController`, `ViewRows` | `ViewDataTest` | Done |
| OFR6 | Open a saved JSON timetable from disk and validate it | Deniz | `MainController#openTimetable`, `TimetableFile#chooseSource` | `EndToEndTest#saveAndReload_producesSameSchedule` | Done |
| OFR4 | Suggest relaxation options when no timetable is found | Hüseyin | `RelaxationPolicy`, `RelaxationOption` | `RelaxationPolicyTest` | Done |
