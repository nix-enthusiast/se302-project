package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for A01 audit findings on {@link ConstraintChecker}.
 */
class ConstraintCheckerAuditTest {

    private static final LocalDate DAY1 = LocalDate.of(2027, 1, 10);
    private static final LocalTime T0900 = LocalTime.of(9, 0);
    private static final LocalTime T1000 = LocalTime.of(10, 0);
    private static final LocalTime T1100 = LocalTime.of(11, 0);
    private static final LocalTime T1300 = LocalTime.of(13, 0);

    private ConstraintChecker checker;

    @BeforeEach
    void setUp() {
        checker = new ConstraintChecker();
    }

    private Student student(String id) { return new Student(id); }
    private Course course(String code, Student... students) {
        Course c = new Course(code);
        for (Student s : students) c.addStudent(s);
        return c;
    }
    private TimeSlot slot(LocalDate date, int index, LocalTime time) {
        return new TimeSlot(date, index, time);
    }
    private ImportedData importedData(List<Course> courses, List<Classroom> rooms) {
        return new ImportedData(rooms, courses, List.of(), Set.of(), Set.of(), null, null, null, null);
    }

    // -------------------------------------------------------------------------
    // A01-1: null slot
    // -------------------------------------------------------------------------

    @Test
    void a01_examWithNullSlot_addsFR8Violation() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, slot(DAY1, 1, T0900));

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, null); // null slot
        ExamAssignment a = new ExamAssignment(room);
        a.getAssignedStudents().add(s1);
        exam.addAssignment(a);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(room));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("null") || v.getMessage().contains("C1")),
                "Null slot must produce an FR8 violation");
        assertFalse(report.isValid());
    }

    // -------------------------------------------------------------------------
    // A01-2: slot date outside the exam period
    // -------------------------------------------------------------------------

    @Test
    void a01_examSlotOutsidePeriod_addsFR8Violation() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1); // only DAY1
        TimeSlot goodSlot = slot(DAY1, 1, T0900);
        period.addSlotToDay(DAY1, goodSlot);

        // Exam placed 10 days after the period ends
        TimeSlot outsideSlot = slot(DAY1.plusDays(10), 1, T0900);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, outsideSlot);
        ExamAssignment a = new ExamAssignment(room);
        a.getAssignedStudents().add(s1);
        exam.addAssignment(a);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(room));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().toLowerCase().contains("period")
                        || v.getMessage().contains("C1")),
                "Slot outside period must produce an FR8 violation");
        assertFalse(report.isValid());
    }

    // -------------------------------------------------------------------------
    // A01-3: slot not in period's configured slots
    // -------------------------------------------------------------------------

    @Test
    void a01_slotNotConfiguredInPeriod_addsFR8Violation() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, slot(DAY1, 1, T0900)); // only 09:00 configured

        // Exam placed at an unconfigured time on the same date
        TimeSlot unconfiguredSlot = slot(DAY1, 2, T1300);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, unconfiguredSlot);
        ExamAssignment a = new ExamAssignment(room);
        a.getAssignedStudents().add(s1);
        exam.addAssignment(a);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(room));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertFalse(report.isValid(), "Exam in unconfigured slot must produce a violation");
    }

    // -------------------------------------------------------------------------
    // A01-4: course in schedule but not in ImportedData
    // -------------------------------------------------------------------------

    @Test
    void a01_courseNotInImportedData_addsFR8Violation() {
        Student s1 = student("S1");
        Course unknown = course("UNKNOWN", s1); // not in ImportedData
        Course known   = course("C1", s1);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        TimeSlot ts = slot(DAY1, 1, T0900);
        period.addSlotToDay(DAY1, ts);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(unknown, ts);
        ExamAssignment a = new ExamAssignment(room);
        a.getAssignedStudents().add(s1);
        exam.addAssignment(a);
        schedule.getExams().add(exam);

        // ImportedData lists only "C1", not "UNKNOWN"
        ImportedData data = importedData(List.of(known), List.of(room));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("UNKNOWN")),
                "Course not in ImportedData must produce an FR8 violation");
        assertFalse(report.isValid());
    }

    // -------------------------------------------------------------------------
    // A01-5: classroom not in ImportedData
    // -------------------------------------------------------------------------

    @Test
    void a01_classroomNotInImportedData_addsFR8Violation() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        Classroom importedRoom  = new Classroom("IMPORTED", 50);
        Classroom unknownRoom   = new Classroom("UNKNOWN_ROOM", 50); // not in data

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        TimeSlot ts = slot(DAY1, 1, T0900);
        period.addSlotToDay(DAY1, ts);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, ts);
        ExamAssignment a = new ExamAssignment(unknownRoom); // uses a room not in data
        a.getAssignedStudents().add(s1);
        exam.addAssignment(a);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(importedRoom));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("UNKNOWN_ROOM")),
                "Classroom not in ImportedData must produce an FR8 violation");
        assertFalse(report.isValid());
    }

    // -------------------------------------------------------------------------
    // A01-6: student seated but not enrolled
    // -------------------------------------------------------------------------

    @Test
    void a01_studentSeatedButNotEnrolled_addsFR8Violation() {
        Student enrolled    = student("ENROLLED");
        Student notEnrolled = student("INTRUDER");
        Course c1 = course("C1", enrolled); // only 'enrolled' is in the roster
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        TimeSlot ts = slot(DAY1, 1, T0900);
        period.addSlotToDay(DAY1, ts);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, ts);
        ExamAssignment a = new ExamAssignment(room);
        a.getAssignedStudents().add(enrolled);
        a.getAssignedStudents().add(notEnrolled); // extra student not on course roster
        exam.addAssignment(a);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(room));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("INTRUDER")),
                "Student seated but not enrolled must produce an FR8 violation");
        assertFalse(report.isValid());
    }

    // -------------------------------------------------------------------------
    // A01-7: student conflict by overlapping time intervals (not just slot index)
    // -------------------------------------------------------------------------

    @Test
    void a01_studentHasOverlappingIntervals_addsFR9Violation() {
        // Two slots on the same day: 09:00 and 10:00; both are 120 min → they overlap
        Student shared = student("S1");
        Course c1 = course("C1", shared);
        Course c2 = course("C2", shared);
        Classroom r1 = new Classroom("R1", 50);
        Classroom r2 = new Classroom("R2", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        TimeSlot ts1 = slot(DAY1, 1, T0900);  // 09:00–11:00
        TimeSlot ts2 = slot(DAY1, 2, T1000);  // 10:00–12:00 → overlaps with ts1
        period.addSlotToDay(DAY1, ts1);
        period.addSlotToDay(DAY1, ts2);

        Schedule schedule = new Schedule(period);
        Exam e1 = new Exam(c1, ts1);
        ExamAssignment a1 = new ExamAssignment(r1);
        a1.getAssignedStudents().add(shared);
        e1.addAssignment(a1);

        Exam e2 = new Exam(c2, ts2);
        ExamAssignment a2 = new ExamAssignment(r2);
        a2.getAssignedStudents().add(shared);
        e2.addAssignment(a2);

        schedule.getExams().add(e1);
        schedule.getExams().add(e2);

        ImportedData data = importedData(List.of(c1, c2), List.of(r1, r2));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertTrue(report.byRule("FR9").stream()
                .anyMatch(v -> v.getMessage().contains("S1")),
                "Overlapping exam intervals must produce an FR9 violation for the shared student");
        assertFalse(report.isValid());
    }

    // -------------------------------------------------------------------------
    // A01-8: room conflict by overlapping time intervals (not just slot index)
    // -------------------------------------------------------------------------

    @Test
    void a01_roomUsedByOverlappingIntervals_addsFR8Violation() {
        // Same room, same date, different slot indices but overlapping times
        Student s1 = student("S1");
        Student s2 = student("S2");
        Course c1 = course("C1", s1);
        Course c2 = course("C2", s2);
        Classroom sharedRoom = new Classroom("R_SHARED", 100);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        TimeSlot ts1 = slot(DAY1, 1, T0900); // 09:00–11:00
        TimeSlot ts2 = slot(DAY1, 2, T1000); // 10:00–12:00 → overlaps
        period.addSlotToDay(DAY1, ts1);
        period.addSlotToDay(DAY1, ts2);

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

        ImportedData data = importedData(List.of(c1, c2), List.of(sharedRoom));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("R_SHARED")),
                "Same room used by overlapping exams must produce an FR8 violation");
        assertFalse(report.isValid());
    }

    // -------------------------------------------------------------------------
    // A01-9: non-overlapping intervals on same day — no spurious violation
    // -------------------------------------------------------------------------

    @Test
    void a01_nonOverlappingIntervals_noSpuriousViolation() {
        // 09:00–11:00 and 13:00–15:00 do not overlap → no FR9 for shared student
        Student shared = student("S1");
        Course c1 = course("C1", shared);
        Course c2 = course("C2", shared);
        Classroom r1 = new Classroom("R1", 50);
        Classroom r2 = new Classroom("R2", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        TimeSlot ts1 = slot(DAY1, 1, T0900); // 09:00–11:00
        TimeSlot ts2 = slot(DAY1, 3, T1300); // 13:00–15:00 (not consecutive to ts1)
        period.addSlotToDay(DAY1, ts1);
        period.addSlotToDay(DAY1, ts2);

        Schedule schedule = new Schedule(period);
        Exam e1 = new Exam(c1, ts1);
        ExamAssignment a1 = new ExamAssignment(r1);
        a1.getAssignedStudents().add(shared);
        e1.addAssignment(a1);

        Exam e2 = new Exam(c2, ts2);
        ExamAssignment a2 = new ExamAssignment(r2);
        a2.getAssignedStudents().add(shared);
        e2.addAssignment(a2);

        schedule.getExams().add(e1);
        schedule.getExams().add(e2);

        ImportedData data = importedData(List.of(c1, c2), List.of(r1, r2));
        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());

        assertTrue(report.byRule("FR9").stream()
                .noneMatch(v -> v.getMessage().contains("overlap") || v.getMessage().contains("same")),
                "Non-overlapping intervals must not produce an overlap/same-slot FR9 violation");
    }
}
