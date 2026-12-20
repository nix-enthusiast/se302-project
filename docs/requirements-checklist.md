# AESS requirements checklist

IDs follow sections 2–4 of AESS_Requirements_Natural_Wording.pdf. The design and older validation messages use FR8 and FR9 as constraint groups. Those labels refer to course, slot, room and student checks covered by FR12–FR19 here.

Complete means implemented with relevant tests. Partial marks platform coverage still pending. Unverified requires clean-host evidence. OFR2 is deferred and disabled.

| ID | Requirement | Owner | Status | Verification |
|---|---|---|---|---|
| FR1 | Import room IDs and capacities through a file dialog | Fatih, Sepehr | Complete | ClassroomFileParserTest, InputWorkflowTest |
| FR2 | Import courses and their enrollment lists | Fatih, Sepehr | Complete | EnrollmentFileParserTest, desktop workflow |
| FR3 | Optionally load independent student and course lists | Fatih, Sepehr | Complete | InputWorkflowTest, ReferenceListParserTest |
| FR4 | Reimport edited external data and regenerate | Fatih, Sepehr | Complete | InputWorkflowTest, period and import checks |
| FR5 | Choose start, days, daily slots and editable start times | Sepehr | Complete | InputWorkflowTest, period and import checks |
| FR6 | Generate and inspect room, student, course and day views | Sepehr, Hüseyin | Complete | ViewsWorkflowTest, ViewDataTest, desktop workflow |
| FR7 | Extend an unsuccessful period and retry | Hüseyin, Sepehr | Complete | RelaxationPolicyTest, GenerationWorkflowTest |
| FR8 | Export a valid timetable as CSV | Fatih, Sepehr | Complete | GenerationWorkflowTest, independent output comparison, StabilizationTest |
| FR9 | Save the current valid timetable locally | Fatih, Sepehr | Complete | ScheduleRepositoryTest, ViewsWorkflowTest, independent output comparison, StabilizationTest |
| FR10 | Open offline Help with formats, steps and views | Emre, Sepehr | Complete | ViewsWorkflowTest, desktop workflow |
| FR11 | Validate formats, data and references with line diagnostics and atomic rejection | Fatih, Sepehr | Complete | Parser tests, InputWorkflowTest, malformed inputs, StabilizationTest |
| FR12 | Schedule one simultaneous exam per course and seat every enrolled student | Hüseyin, Deniz | Complete | SchedulerEngineTest, RoomAssignerTest, reference enumeration, StabilizationTest |
| FR13 | Prevent overlapping exams for a student | Hüseyin, Deniz | Complete | ConstraintCheckerTest, negative controls |
| FR14 | Leave a complete configured slot between same-day exams | Hüseyin, Fatih, Deniz | Complete | GenerationWorkflowTest, reference enumeration |
| FR15 | Limit each student to two exams per date | Hüseyin, Deniz | Complete | ConstraintCheckerTest, SchedulerEngineTest, independent output comparison |
| FR16 | Respect room capacity, avoid double bookings and split large exams | Hüseyin, Deniz | Complete | RoomAssignerTest, negative controls, desktop workflow, StabilizationTest |
| FR17 | Use configured available dates and slots only | Sepehr, Hüseyin, Deniz | Complete | ViewsWorkflowTest, period and import checks, negative controls, StabilizationTest |
| FR18 | Report failure accurately and offer changes without publishing partial results | Hüseyin, Sepehr | Complete | GenerationWorkflowTest, constructed packing cases, StabilizationTest |
| FR19 | Validate every mandatory rule before display, save and export | Deniz, Sepehr | Complete | ConstraintCheckerTest, GenerationWorkflowTest, negative controls, StabilizationTest |
| NFR1 | Use English throughout the UI, errors, Help and CSV headings | Sepehr, Deniz, Emre | Complete | MessagesTest, desktop workflow, independent output comparison |
| NFR2 | Standalone single-user desktop on Windows 10 and 11 x64 | Emre, Deniz | Partial | Native image launch, InputWorkflowTest |
| NFR3 | Work offline without separately configured services or runtime | Emre | Partial | Native launch, ImageTest, package checks |
| NFR4 | Install the app and Help through a single Windows setup | Emre | Unverified | ISCC build and resource inspection |
| NFR5 | Preserve accepted data and timetable when an input is rejected | Fatih, Sepehr | Complete | InputWorkflowTest, ViewsWorkflowTest, period and import checks |
| OFR1 | Optionally constrain split rooms to one building block and floor | Hüseyin, Fatih, Sepehr, Deniz | Complete | RoomAssignerTest, desktop workflow, negative controls |
| OFR2 | Select an optimization goal and improve a valid schedule | Deniz, Sepehr | Missing | SchedulerEngineTest, options dialog |
| OFR3 | Compare distinct valid schedules, filter free or occupied intervals and disclose coverage | Hüseyin, Sepehr | Complete | ViewsWorkflowTest, desktop workflow, reference enumeration |
| OFR4 | Block whole days or selected intervals before generation | Sepehr, Fatih | Complete | ViewsWorkflowTest, period and import checks, desktop workflow |

Run `mvn clean verify` in a graphical desktop session. Independent enumeration and manual desktop checks supplement the repository tests. Follow [the deployment checklist](dep-checklist.md) on each clean target. Record the tested installer hash separately for each build.
