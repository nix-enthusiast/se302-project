package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for A02 (overlapping slots) and A06 (search-limit reporting)
 * audit findings on {@link SchedulerEngine}.
 */
class SchedulerEngineAuditTest {

    private static final LocalDate MON = LocalDate.of(2027, 1, 11);
    private static final LocalTime T0900 = LocalTime.of(9, 0);
    private static final LocalTime T1000 = LocalTime.of(10, 0);
    private static final LocalTime T1100 = LocalTime.of(11, 0);

    private SchedulerEngine engine() {
        return new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), new ConstraintChecker());
    }

    private static ImportedData data(List<Course> courses, List<Classroom> rooms) {
        Set<Student> students = new HashSet<>();
        for (Course c : courses) students.addAll(c.getEnrolledStudents());
        return new ImportedData(rooms, courses, new ArrayList<>(students),
                Set.of(), Set.of(), null, null, null, null);
    }

    private static Course course(String code, int size) {
        Course c = new Course(code);
        for (int i = 0; i < size; i++) c.addStudent(new Student(code + "_" + i));
        return c;
    }

    // -------------------------------------------------------------------------
    // A02: period with overlapping slots → NO_TIMETABLE, not a crash
    // -------------------------------------------------------------------------

    @Test
    void a02_overlappingSlots_returnsFailure() {
        // One room of capacity 1, two unrelated 1-student courses,
        // slots 09:00 and 10:00 on the same day — they overlap (120-min exams).
        Course c1 = course("C1", 1);
        Course c2 = course("C2", 1);
        Classroom room = new Classroom("R1", 1);

        ExamPeriod period = new ExamPeriod(MON, 1);
        period.addSlotToDay(MON, new TimeSlot(MON, 1, T0900));
        period.addSlotToDay(MON, new TimeSlot(MON, 2, T1000)); // overlaps with 09:00

        ImportedData d = data(List.of(c1, c2), List.of(room));
        SchedulingResult result = engine().generate(d, period, new SchedulingOptions(), () -> false);

        // A02: must NOT produce SUCCESS
        assertEquals(SchedulingResult.Status.NO_TIMETABLE, result.status,
                "Overlapping slots on the same day must not yield a valid timetable");
        assertNull(result.candidate, "No candidate schedule may be returned for overlapping slots");
        assertFalse(result.reasons.isEmpty(), "Failure reasons must be present");
    }

    @Test
    void a02_overlappingSlots_constraintCheckerRejectsSameRoomSameDayOverlap() {
        // ConstraintChecker rejects two exams in the SAME room whose 120-minute
        // intervals overlap on the same day — this is the FR8 room-exclusivity rule
        // applied with real time intervals (A01 fix).
        Student s1 = new Student("S1");
        Student s2 = new Student("S2");
        Course c1 = new Course("C1"); c1.addStudent(s1);
        Course c2 = new Course("C2"); c2.addStudent(s2);
        Classroom sharedRoom = new Classroom("R_SHARED", 20);

        ExamPeriod period = new ExamPeriod(MON, 1);
        TimeSlot ts1 = new TimeSlot(MON, 1, T0900);  // 09:00–11:00
        TimeSlot ts2 = new TimeSlot(MON, 2, T1000);  // 10:00–12:00 → overlaps with ts1
        period.addSlotToDay(MON, ts1);
        period.addSlotToDay(MON, ts2);

        Schedule schedule = new Schedule(period);
        Exam e1 = new Exam(c1, ts1);
        ExamAssignment a1 = new ExamAssignment(sharedRoom);
        a1.getAssignedStudents().add(s1);
        e1.addAssignment(a1);

        Exam e2 = new Exam(c2, ts2);
        ExamAssignment a2 = new ExamAssignment(sharedRoom);
        a2.getAssignedStudents().add(s2);
        e2.addAssignment(a2);

        schedule.getExams().add(e1);
        schedule.getExams().add(e2);

        ImportedData d = data(List.of(c1, c2), List.of(sharedRoom));
        ConstraintChecker checker = new ConstraintChecker();
        ValidationReport report = checker.check(schedule, d, new SchedulingOptions());

        // The same room is used by exams at 09:00–11:00 and 10:00–12:00 → they overlap.
        assertTrue(report.byRule("FR8").stream()
                        .anyMatch(v -> v.getMessage().contains("R_SHARED")),
                "Same room used at overlapping times must produce an FR8 violation");
        assertFalse(report.isValid());
    }

    @Test
    void a02_nonOverlappingSlots_allowed() {
        // 09:00 and 11:00 — exactly back-to-back (no overlap), so period is valid
        Course c1 = course("C1", 1);
        Course c2 = course("C2", 1);
        Classroom room = new Classroom("R1", 2);

        ExamPeriod period = new ExamPeriod(MON, 1);
        period.addSlotToDay(MON, new TimeSlot(MON, 1, T0900));
        period.addSlotToDay(MON, new TimeSlot(MON, 2, T1100)); // 11:00 starts when 09:00 ends

        ImportedData d = data(List.of(c1, c2), List.of(room));
        SchedulingResult result = engine().generate(d, period, new SchedulingOptions(), () -> false);

        // 09:00–11:00 and 11:00–13:00 do NOT overlap, so the period is accepted
        // (they are consecutive, but that only matters for the same student)
        assertNotNull(result, "Engine must return a result for a non-overlapping period");
        assertNotEquals(SchedulingResult.Status.NO_TIMETABLE, result.status,
                "Non-overlapping slots must not be rejected as overlapping");
    }

    // -------------------------------------------------------------------------
    // A06: bounded fallback should report SEARCH_LIMIT_REACHED, not seat shortage
    // -------------------------------------------------------------------------

    @Test
    void a06_roomAssignerCapReportedAsLimitReached() {
        // 20 rooms (1 seat each) and 5 courses (4 students each, total 20 students).
        // The 5 courses exactly use all seats, but each slot can hold all 5 at once
        // (since students are disjoint). With a single slot, the engine should either
        // find a valid timetable or report SEARCH_LIMIT_REACHED — never seat shortage.
        List<Course> courses = new ArrayList<>();
        List<Classroom> rooms = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Course c = new Course("C" + i);
            for (int j = 0; j < 4; j++) c.addStudent(new Student("S" + i + "_" + j));
            courses.add(c);
        }
        for (int i = 0; i < 20; i++) rooms.add(new Classroom("R" + i, 1));

        ImportedData d = data(courses, rooms);
        ExamPeriod period = new ExamPeriod(MON, 1);
        period.addSlotToDay(MON, new TimeSlot(MON, 1, T0900));

        SchedulingResult result = engine().generate(d, period, new SchedulingOptions(), () -> false);

        // Either a valid solution was found, or the search limit was reached —
        // but it must NEVER produce a "seat shortage" proven-infeasible result.
        if (result.status == SchedulingResult.Status.NO_TIMETABLE) {
            assertNotEquals(SchedulingResult.FailureKind.PROVEN_INFEASIBLE, result.failureKind,
                    "A capped room-assignment attempt must not be reported as proven infeasible (seat shortage). "
                    + "Reasons: " + result.reasons);
            // May be SEARCH_LIMIT_REACHED or SEARCH_COMPLETED_NO_RESULT
            // (depending on whether the backtracking cap is hit in this scenario).
        }
        // If SUCCESS, the assignment was found — that's also correct.
    }

    // -------------------------------------------------------------------------
    // A06: generateAlternatives must report exhaustive=false when limit is hit
    // -------------------------------------------------------------------------

    @Test
    void a06_alternativesExhaustiveFalseWhenLimitHit() {
        // With a very low node limit the alternatives search is interrupted
        Course c1 = course("C1", 1);
        Course c2 = course("C2", 1);
        Classroom room = new Classroom("R1", 2);

        ExamPeriod period = new ExamPeriod(MON, 1);
        period.addSlotToDay(MON, new TimeSlot(MON, 1, T0900));
        period.addSlotToDay(MON, new TimeSlot(MON, 2, T1100));

        ImportedData d = data(List.of(c1, c2), List.of(room));
        SchedulingOptions opts = new SchedulingOptions();
        opts.setMaxSearchNodes(1); // force limit immediately

        AlternativeSearchResult alts = engine().generateAlternatives(d, period, opts, 10, () -> false);

        // exhaustive must be false when the search was cut short
        assertFalse(alts.exhaustive,
                "generateAlternatives must report exhaustive=false when the search limit was reached");
    }
}
