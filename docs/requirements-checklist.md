# Requirements Checklist — Milestone 3

> **Legend:** Owner is taken from the README package/owner table and class-level
> Javadoc `Owner:` tags.  Status is set to **Done** for items implemented and
> tested on this branch; everything else is **Not started**.

---

## Functional Requirements (FR)

| ID | Short description | Owner | Implementing classes | Proving test | Status |
|---|---|---|---|---|---|
| FR1 | Import classroom data from a semicolon-delimited text file | Fatih | `ClassroomFileParser`, `DataImporter` | `EndToEndTest` | Not started |
| FR2 | Import student enrolment data from a text file | Fatih | `EnrollmentFileParser`, `DataImporter` | `EndToEndTest` | Not started |
| FR3 | Import student and course reference lists | Fatih | `ReferenceListParser`, `DataImporter` | `EndToEndTest` | Not started |
| FR4 | All-or-nothing import: reject all files if any one fails | Fatih | `DataImporter` | `EndToEndTest#invalidClassroomFile_throwsFileFormatException_andPreviousDataKept` | Not started |
| FR5 | Generate a conflict-free exam timetable via backtracking | Hüseyin | `SchedulerEngine`, `ConflictGraphBuilder` | `EndToEndTest#feasibleData_tenDays_producesValidTimetable` | Not started |
| FR6 | Assign classrooms to exams respecting seat capacity | Hüseyin | `RoomAssigner` | `EndToEndTest` | Not started |
| FR7 | Detect and report proven infeasibility before full search | Hüseyin | `SchedulerEngine#preCheck`, `FeasibilityReport` | `EndToEndTest#feasibleData_fiveDays_producesNoValidTimetable` | Not started |
| FR8 | Prohibit consecutive exams for the same student on the same day | Deniz | `ConstraintChecker`, `Violation`, `ValidationReport` | `ValidationReportTest`, `ViolationTest` | Done |
| FR9 | Prohibit more than two exams per student per day | Deniz | `ConstraintChecker`, `Violation`, `ValidationReport` | `ValidationReportTest`, `ViolationTest` | Done |
| FR10 | Save a valid timetable to a JSON file and reload it | Fatih | `ScheduleRepository` | `EndToEndTest#saveAndReload_producesSameSchedule` | Not started |

---

## Non-Functional Requirements (NFR)

| ID | Short description | Owner | Implementing classes | Proving test | Status |
|---|---|---|---|---|---|
| NFR1 | Search must complete or be cancellable within a reasonable time limit | Hüseyin | `SchedulerEngine` (cancellation via `BooleanSupplier`) | `EndToEndTest` | Not started |
| NFR2 | Application must run on Windows 10/11 with JDK 21 | All | Build config (`pom.xml`, `AppPaths`) | `AppPathsTest` | Done |
| NFR3 | All user-facing strings must be in English | Deniz | `Messages` | `MessagesTest` | Done |

---

## Optional / Extended Functional Requirements (OFR)

| ID | Short description | Owner | Implementing classes | Proving test | Status |
|---|---|---|---|---|---|
| OFR1 | Filter classrooms by building block and floor preference | Fatih / Hüseyin | `Classroom#isSameBlockAndFloor`, `RoomAssigner` | — | Not started |
| OFR2 | Assign scheduling priorities to courses | Fatih / Hüseyin | `Course#getPriority`, `PriorityOrderGoal` | — | Not started |
| OFR3 | Export timetable to CSV for spreadsheet import | Fatih | `ScheduleRepository#exportToCsv` | — | Not started |
| OFR4 | Suggest relaxation options when no timetable is found | Hüseyin | `RelaxationPolicy`, `RelaxationOption` | — | Not started |
