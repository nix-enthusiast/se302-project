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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ConstraintChecker}.
 *
 * <p>All tests use small hand-built domain objects so there is no dependency
 * on file parsers or the scheduling engine.</p>
 */
class ConstraintCheckerTest {

    // -------------------------------------------------------------------------
    // Shared fixtures
    // -------------------------------------------------------------------------

    private static final LocalDate DAY1 = LocalDate.of(2027, 1, 10);
    private static final LocalDate DAY2 = LocalDate.of(2027, 1, 11);

    /** Slot 0 on DAY1: 09:00–11:00 */
    private static final LocalTime T0900 = LocalTime.of(9, 0);
    /** Slot 1 on DAY1: 11:00–13:00 (consecutive to slot 0) */
    private static final LocalTime T1100 = LocalTime.of(11, 0);
    /** Slot 2 on DAY1: 14:00–16:00 (not consecutive to slots 0/1) */
    private static final LocalTime T1400 = LocalTime.of(14, 0);

    private ConstraintChecker checker;

    @BeforeEach
    void setUp() {
        checker = new ConstraintChecker();
    }

    // =========================================================================
    // Helper factories
    // =========================================================================

    private TimeSlot slot(LocalDate date, int index, LocalTime startTime) {
        return new TimeSlot(date, index, startTime);
    }

    private TimeSlot unavailableSlot(LocalDate date, int index, LocalTime startTime) {
        TimeSlot s = new TimeSlot(date, index, startTime);
        s.setAvailable(false);
        return s;
    }

    private Student student(String id) {
        return new Student(id);
    }

    private Course course(String code, Student... students) {
        Course c = new Course(code);
        for (Student s : students) {
            c.addStudent(s);
        }
        return c;
    }

    /**
     * Builds a minimal valid Schedule: each course has one ExamAssignment with
     * a room big enough and all enrolled students placed in that room.
     */
    private Schedule buildValidSchedule(ExamPeriod period,
                                         List<Course> courses,
                                         List<TimeSlot> slots,
                                         List<Classroom> rooms) {
        Schedule schedule = new Schedule(period);
        for (int i = 0; i < courses.size(); i++) {
            Course c = courses.get(i);
            TimeSlot ts = slots.get(i % slots.size());
            Classroom room = rooms.get(i % rooms.size());
            Exam exam = new Exam(c, ts);
            ExamAssignment assignment = new ExamAssignment(room);
            for (Student s : c.getEnrolledStudents()) {
                assignment.getAssignedStudents().add(s);
            }
            exam.addAssignment(assignment);
            schedule.getExams().add(exam);
        }
        return schedule;
    }

    private ImportedData importedData(List<Course> courses, List<Classroom> rooms) {
        return new ImportedData(rooms, courses, List.of(), Set.of(), Set.of(),
                null, null, null, null);
    }

    // =========================================================================
    // canPlace — FR8: slot availability
    // =========================================================================

    @Test
    void canPlace_availableSlot_returnsTrue() {
        Student s1 = student("S1");
        Course c = course("C1", s1);
        TimeSlot slot = slot(DAY1, 0, T0900);

        PartialTimetable state = new PartialTimetable();
        state.slotOf = new java.util.HashMap<>();
        state.coursesIn = new java.util.HashMap<>();
        state.examsPerDay = new java.util.HashMap<>();
        state.rooms = new java.util.HashMap<>();

        assertTrue(checker.canPlace(c, slot, state, null));
    }

    @Test
    void canPlace_unavailableSlot_returnsFalse() {
        Student s1 = student("S1");
        Course c = course("C1", s1);
        TimeSlot unavailable = unavailableSlot(DAY1, 0, T0900);

        PartialTimetable state = new PartialTimetable();
        state.slotOf = new java.util.HashMap<>();
        state.coursesIn = new java.util.HashMap<>();
        state.examsPerDay = new java.util.HashMap<>();
        state.rooms = new java.util.HashMap<>();

        assertFalse(checker.canPlace(c, unavailable, state, null));
    }

    // =========================================================================
    // canPlace — FR9: same slot conflict
    // =========================================================================

    @Test
    void canPlace_studentAlreadyInSameSlot_returnsFalse() {
        Student shared = student("S1");
        Course placed = course("C_PLACED", shared);
        Course toPlace = course("C_NEW", shared);

        TimeSlot slot0 = slot(DAY1, 0, T0900);

        PartialTimetable state = new PartialTimetable();
        state.slotOf = new java.util.HashMap<>();
        state.slotOf.put(placed, slot0);
        state.coursesIn = new java.util.HashMap<>();
        state.coursesIn.put(slot0, new ArrayList<>(List.of(placed)));
        state.examsPerDay = new java.util.HashMap<>();
        state.examsPerDay.put(shared, new java.util.HashMap<>(java.util.Map.of(DAY1, 1)));
        state.rooms = new java.util.HashMap<>();

        assertFalse(checker.canPlace(toPlace, slot0, state, null));
    }

    @Test
    void canPlace_noSharedStudentInSameSlot_returnsTrue() {
        Student s1 = student("S1");
        Student s2 = student("S2");
        Course placed = course("C_PLACED", s1);
        Course toPlace = course("C_NEW", s2);

        TimeSlot slot0 = slot(DAY1, 0, T0900);
        TimeSlot slot1 = slot(DAY1, 1, T1100);

        PartialTimetable state = new PartialTimetable();
        state.slotOf = new java.util.HashMap<>();
        state.slotOf.put(placed, slot0);
        state.coursesIn = new java.util.HashMap<>();
        state.coursesIn.put(slot0, new ArrayList<>(List.of(placed)));
        state.examsPerDay = new java.util.HashMap<>();
        state.examsPerDay.put(s1, new java.util.HashMap<>(java.util.Map.of(DAY1, 1)));
        state.rooms = new java.util.HashMap<>();

        // s2 has no conflicts — slot1 is free
        assertTrue(checker.canPlace(toPlace, slot1, state, null));
    }

    // =========================================================================
    // canPlace — FR9: consecutive slots
    // =========================================================================

    @Test
    void canPlace_studentHasExamInConsecutiveSlot_returnsFalse() {
        Student shared = student("S1");
        Course placed = course("C_PLACED", shared);
        Course toPlace = course("C_NEW", shared);

        // slot0: 09:00, slot1: 11:00 — slot1.isConsecutiveTo(slot0) is true
        TimeSlot slot0 = slot(DAY1, 0, T0900);
        TimeSlot slot1 = slot(DAY1, 1, T1100);

        PartialTimetable state = new PartialTimetable();
        state.slotOf = new java.util.HashMap<>();
        state.slotOf.put(placed, slot0);
        state.coursesIn = new java.util.HashMap<>();
        state.coursesIn.put(slot0, new ArrayList<>(List.of(placed)));
        state.examsPerDay = new java.util.HashMap<>();
        state.examsPerDay.put(shared, new java.util.HashMap<>(java.util.Map.of(DAY1, 1)));
        state.rooms = new java.util.HashMap<>();

        // Placing toPlace in slot1 (consecutive to slot0 on DAY1) should fail
        assertFalse(checker.canPlace(toPlace, slot1, state, null));
    }

    @Test
    void canPlace_studentHasExamOnDifferentDayOnly_returnsTrue() {
        Student shared = student("S1");
        Course placed = course("C_PLACED", shared);
        Course toPlace = course("C_NEW", shared);

        TimeSlot slotDay2 = slot(DAY2, 0, T0900);  // different day
        TimeSlot slotDay1 = slot(DAY1, 1, T1100);

        PartialTimetable state = new PartialTimetable();
        state.slotOf = new java.util.HashMap<>();
        state.slotOf.put(placed, slotDay2);
        state.coursesIn = new java.util.HashMap<>();
        state.coursesIn.put(slotDay2, new ArrayList<>(List.of(placed)));
        state.examsPerDay = new java.util.HashMap<>();
        state.examsPerDay.put(shared, new java.util.HashMap<>(java.util.Map.of(DAY2, 1)));
        state.rooms = new java.util.HashMap<>();

        // DAY1 is free — no conflict
        assertTrue(checker.canPlace(toPlace, slotDay1, state, null));
    }

    // =========================================================================
    // canPlace — FR9: too many exams per day
    // =========================================================================

    @Test
    void canPlace_studentAlreadyHasTwoExamsOnDay_returnsFalse() {
        Student shared = student("S1");
        Course toPlace = course("C_NEW", shared);
        TimeSlot slot = slot(DAY1, 2, T1400);

        PartialTimetable state = new PartialTimetable();
        state.slotOf = new java.util.HashMap<>();
        state.coursesIn = new java.util.HashMap<>();
        state.examsPerDay = new java.util.HashMap<>();
        // Student already has 2 exams on DAY1
        state.examsPerDay.put(shared, new java.util.HashMap<>(java.util.Map.of(DAY1, 2)));
        state.rooms = new java.util.HashMap<>();

        assertFalse(checker.canPlace(toPlace, slot, state, null));
    }

    @Test
    void canPlace_studentHasOneExamOnDay_returnsTrue() {
        Student shared = student("S1");
        Course toPlace = course("C_NEW", shared);
        TimeSlot slot = slot(DAY1, 2, T1400);

        PartialTimetable state = new PartialTimetable();
        state.slotOf = new java.util.HashMap<>();
        state.coursesIn = new java.util.HashMap<>();
        state.examsPerDay = new java.util.HashMap<>();
        // Student has only 1 exam on DAY1
        state.examsPerDay.put(shared, new java.util.HashMap<>(java.util.Map.of(DAY1, 1)));
        state.rooms = new java.util.HashMap<>();

        assertTrue(checker.canPlace(toPlace, slot, state, null));
    }

    // =========================================================================
    // check — FR8: course scheduled exactly once
    // =========================================================================

    @Test
    void check_allCoursesScheduledOnce_noFR8CourseViolations() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 2);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = buildValidSchedule(period, List.of(c1), List.of(ts0), List.of(room));
        ImportedData data = importedData(List.of(c1), List.of(room));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertEquals(0, report.byRule("FR8").stream()
                .filter(v -> v.getMessage().contains("C1") && v.getMessage().contains("not scheduled"))
                .count());
    }

    @Test
    void check_courseMissing_addsF8Violation() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        Course c2 = course("C2", s1); // c2 NOT in schedule
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        // Schedule only contains c1
        Schedule schedule = buildValidSchedule(period, List.of(c1), List.of(ts0), List.of(room));
        ImportedData data = importedData(List.of(c1, c2), List.of(room));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        List<Violation> fr8 = report.byRule("FR8");
        assertTrue(fr8.stream().anyMatch(v -> v.getMessage().contains("C2")),
                "Missing course C2 should produce an FR8 violation");
    }

    @Test
    void check_courseDuplicated_addsFR8Violation() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        TimeSlot ts1 = slot(DAY1, 1, T1100);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);
        period.addSlotToDay(DAY1, ts1);

        Schedule schedule = new Schedule(period);
        // Add c1 twice — deliberate duplicate
        Exam e1 = new Exam(c1, ts0);
        ExamAssignment a1 = new ExamAssignment(room);
        a1.getAssignedStudents().add(s1);
        e1.addAssignment(a1);
        Exam e2 = new Exam(c1, ts1);
        ExamAssignment a2 = new ExamAssignment(room);
        a2.getAssignedStudents().add(s1);
        e2.addAssignment(a2);
        schedule.getExams().add(e1);
        schedule.getExams().add(e2);

        ImportedData data = importedData(List.of(c1), List.of(room));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("C1") && v.getMessage().contains("more than once")),
                "Duplicate course C1 should produce an FR8 violation");
    }

    // =========================================================================
    // check — FR8: slot availability
    // =========================================================================

    @Test
    void check_examInUnavailableSlot_addsFR8Violation() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        TimeSlot unavailable = unavailableSlot(DAY1, 0, T0900);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, unavailable);
        period.markUnavailable(unavailable);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, unavailable);
        ExamAssignment assignment = new ExamAssignment(room);
        assignment.getAssignedStudents().add(s1);
        exam.addAssignment(assignment);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(room));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("unavailable")),
                "Exam in unavailable slot should produce an FR8 violation");
    }

    // =========================================================================
    // check — FR8: room capacity
    // =========================================================================

    @Test
    void check_roomCapacityExceeded_addsFR8Violation() {
        Student s1 = student("S1");
        Student s2 = student("S2");
        Course c1 = course("C1", s1, s2);
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom tinyRoom = new Classroom("R_TINY", 1); // only 1 seat, 2 students

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, ts0);
        ExamAssignment assignment = new ExamAssignment(tinyRoom);
        assignment.getAssignedStudents().add(s1);
        assignment.getAssignedStudents().add(s2); // over capacity
        exam.addAssignment(assignment);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(tinyRoom));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("R_TINY")),
                "Exceeding room capacity should produce an FR8 violation");
    }

    @Test
    void check_roomCapacitySufficient_noCapacityViolation() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom bigRoom = new Classroom("R_BIG", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = buildValidSchedule(period, List.of(c1), List.of(ts0), List.of(bigRoom));
        ImportedData data = importedData(List.of(c1), List.of(bigRoom));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR8").stream()
                .noneMatch(v -> v.getMessage().contains("capacity")),
                "Sufficient room capacity should produce no capacity violation");
    }

    // =========================================================================
    // check — FR8: room exclusivity
    // =========================================================================

    @Test
    void check_roomUsedByTwoExamsInSameSlot_addsFR8Violation() {
        Student s1 = student("S1");
        Student s2 = student("S2");
        Course c1 = course("C1", s1);
        Course c2 = course("C2", s2);
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom sharedRoom = new Classroom("R_SHARED", 50);
        sharedRoom.setBuildingBlock("A");
        sharedRoom.setFloor(1);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = new Schedule(period);
        Exam e1 = new Exam(c1, ts0);
        ExamAssignment a1 = new ExamAssignment(sharedRoom);
        a1.getAssignedStudents().add(s1);
        e1.addAssignment(a1);

        Exam e2 = new Exam(c2, ts0);
        ExamAssignment a2 = new ExamAssignment(sharedRoom);
        a2.getAssignedStudents().add(s2);
        e2.addAssignment(a2);

        schedule.getExams().add(e1);
        schedule.getExams().add(e2);

        ImportedData data = importedData(List.of(c1, c2), List.of(sharedRoom));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("R_SHARED")),
                "Same room used twice in one slot should produce an FR8 violation");
    }

    // =========================================================================
    // check — FR8: student in exactly one room
    // =========================================================================

    @Test
    void check_enrolledStudentMissingFromAssignment_addsFR8Violation() {
        Student s1 = student("S1");
        Student s2 = student("S2"); // enrolled but NOT placed in any room
        Course c1 = course("C1", s1, s2);
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, ts0);
        ExamAssignment assignment = new ExamAssignment(room);
        assignment.getAssignedStudents().add(s1); // s2 intentionally omitted
        exam.addAssignment(assignment);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(room));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR8").stream()
                .anyMatch(v -> v.getMessage().contains("S2")),
                "Unplaced enrolled student should produce an FR8 violation");
    }

    // =========================================================================
    // check — FR9: same slot
    // =========================================================================

    @Test
    void check_studentHasTwoExamsSameSlot_addsFR9Violation() {
        Student shared = student("S1");
        Course c1 = course("C1", shared);
        Course c2 = course("C2", shared);
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom r1 = new Classroom("R1", 50);
        Classroom r2 = new Classroom("R2", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = new Schedule(period);
        Exam e1 = new Exam(c1, ts0);
        ExamAssignment a1 = new ExamAssignment(r1);
        a1.getAssignedStudents().add(shared);
        e1.addAssignment(a1);

        Exam e2 = new Exam(c2, ts0);
        ExamAssignment a2 = new ExamAssignment(r2);
        a2.getAssignedStudents().add(shared);
        e2.addAssignment(a2);

        schedule.getExams().add(e1);
        schedule.getExams().add(e2);

        ImportedData data = importedData(List.of(c1, c2), List.of(r1, r2));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR9").stream()
                .anyMatch(v -> v.getMessage().contains("S1")),
                "Student with two exams in the same slot should produce an FR9 violation");
    }

    // =========================================================================
    // check — FR9: consecutive slots
    // =========================================================================

    @Test
    void check_studentHasExamsInConsecutiveSlots_addsFR9Violation() {
        Student shared = student("S1");
        Course c1 = course("C1", shared);
        Course c2 = course("C2", shared);
        // slot0 09:00, slot1 11:00 — consecutive
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        TimeSlot ts1 = slot(DAY1, 1, T1100);
        Classroom r1 = new Classroom("R1", 50);
        Classroom r2 = new Classroom("R2", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);
        period.addSlotToDay(DAY1, ts1);

        Schedule schedule = new Schedule(period);
        Exam e1 = new Exam(c1, ts0);
        ExamAssignment a1 = new ExamAssignment(r1);
        a1.getAssignedStudents().add(shared);
        e1.addAssignment(a1);

        Exam e2 = new Exam(c2, ts1);
        ExamAssignment a2 = new ExamAssignment(r2);
        a2.getAssignedStudents().add(shared);
        e2.addAssignment(a2);

        schedule.getExams().add(e1);
        schedule.getExams().add(e2);

        ImportedData data = importedData(List.of(c1, c2), List.of(r1, r2));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR9").stream()
                .anyMatch(v -> v.getMessage().contains("consecutive") && v.getMessage().contains("S1")),
                "Consecutive-slot violation should produce an FR9 violation");
    }

    @Test
    void check_studentExamsNotConsecutive_noConsecutiveViolation() {
        Student shared = student("S1");
        Course c1 = course("C1", shared);
        Course c2 = course("C2", shared);
        // slot0 09:00, slot2 14:00 — NOT consecutive (gap in between)
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        TimeSlot ts2 = slot(DAY1, 2, T1400);
        Classroom r1 = new Classroom("R1", 50);
        Classroom r2 = new Classroom("R2", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);
        period.addSlotToDay(DAY1, ts2);

        Schedule schedule = new Schedule(period);
        Exam e1 = new Exam(c1, ts0);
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
                .noneMatch(v -> v.getMessage().contains("consecutive")),
                "Non-consecutive slots should not produce a consecutive-slot violation");
    }

    // =========================================================================
    // check — FR9: more than two exams per day
    // =========================================================================

    @Test
    void check_studentHasThreeExamsOnSameDay_addsFR9Violation() {
        Student shared = student("S1");
        Course c1 = course("C1", shared);
        Course c2 = course("C2", shared);
        Course c3 = course("C3", shared);
        // Three non-consecutive slots on DAY1
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        TimeSlot ts1 = slot(DAY1, 1, T1100);
        TimeSlot ts2 = slot(DAY1, 2, T1400);
        Classroom r1 = new Classroom("R1", 50);
        Classroom r2 = new Classroom("R2", 50);
        Classroom r3 = new Classroom("R3", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);
        period.addSlotToDay(DAY1, ts1);
        period.addSlotToDay(DAY1, ts2);

        Schedule schedule = new Schedule(period);
        for (int i = 0; i < 3; i++) {
            Course c = List.of(c1, c2, c3).get(i);
            TimeSlot ts = List.of(ts0, ts1, ts2).get(i);
            Classroom r = List.of(r1, r2, r3).get(i);
            Exam exam = new Exam(c, ts);
            ExamAssignment a = new ExamAssignment(r);
            a.getAssignedStudents().add(shared);
            exam.addAssignment(a);
            schedule.getExams().add(exam);
        }

        ImportedData data = importedData(List.of(c1, c2, c3), List.of(r1, r2, r3));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertTrue(report.byRule("FR9").stream()
                .anyMatch(v -> v.getMessage().contains("3") && v.getMessage().contains("S1")),
                "Three exams on one day should produce an FR9 violation");
    }

    // =========================================================================
    // check — OFR1: same block and floor
    // =========================================================================

    @Test
    void check_roomsNotSameBlockAndFloor_oFR1ViolationWhenOptionEnabled() {
        Student s1 = student("S1");
        Student s2 = student("S2");
        Course c1 = course("C1", s1, s2);
        TimeSlot ts0 = slot(DAY1, 0, T0900);

        Classroom rA1 = new Classroom("RA1", 50);
        rA1.setBuildingBlock("A"); rA1.setFloor(1);
        Classroom rB1 = new Classroom("RB1", 50);
        rB1.setBuildingBlock("B"); rB1.setFloor(1); // different block

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, ts0);
        ExamAssignment a1 = new ExamAssignment(rA1);
        a1.getAssignedStudents().add(s1);
        exam.addAssignment(a1);
        ExamAssignment a2 = new ExamAssignment(rB1);
        a2.getAssignedStudents().add(s2);
        exam.addAssignment(a2);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(rA1, rB1));

        SchedulingOptions opts = new SchedulingOptions();
        opts.setSameBlockAndFloor(true);

        ValidationReport report = checker.check(schedule, data, opts);
        assertTrue(report.byRule("OFR1").stream()
                .anyMatch(v -> v.getMessage().contains("C1")),
                "Rooms in different blocks should produce OFR1 violation when option is enabled");
    }

    @Test
    void check_roomsSameBlockAndFloor_noOFR1ViolationWhenOptionEnabled() {
        Student s1 = student("S1");
        Student s2 = student("S2");
        Course c1 = course("C1", s1, s2);
        TimeSlot ts0 = slot(DAY1, 0, T0900);

        Classroom rA1a = new Classroom("RA1a", 10);
        rA1a.setBuildingBlock("A"); rA1a.setFloor(1);
        Classroom rA1b = new Classroom("RA1b", 10);
        rA1b.setBuildingBlock("A"); rA1b.setFloor(1); // same block+floor

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = new Schedule(period);
        Exam exam = new Exam(c1, ts0);
        ExamAssignment a1 = new ExamAssignment(rA1a);
        a1.getAssignedStudents().add(s1);
        exam.addAssignment(a1);
        ExamAssignment a2 = new ExamAssignment(rA1b);
        a2.getAssignedStudents().add(s2);
        exam.addAssignment(a2);
        schedule.getExams().add(exam);

        ImportedData data = importedData(List.of(c1), List.of(rA1a, rA1b));

        SchedulingOptions opts = new SchedulingOptions();
        opts.setSameBlockAndFloor(true);

        ValidationReport report = checker.check(schedule, data, opts);
        assertTrue(report.byRule("OFR1").isEmpty(),
                "Rooms in same block+floor should not produce OFR1 violation");
    }

    // =========================================================================
    // check — multiple violations in one schedule
    // =========================================================================

    @Test
    void check_scheduleWithMultipleViolations_reportsAllOfThem() {
        Student s1 = student("S1");
        Student s2 = student("S2");
        // c1 is missing, c2 uses unavailable slot, c3 is over capacity
        Course c1 = course("C1", s1);
        Course c2 = course("C2", s2);
        Course c3 = course("C3", s1, s2);

        TimeSlot goodSlot = slot(DAY1, 0, T0900);
        TimeSlot badSlot  = unavailableSlot(DAY1, 1, T1100);
        Classroom tinyRoom = new Classroom("R_TINY", 1);
        Classroom bigRoom  = new Classroom("R_BIG", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, goodSlot);
        period.addSlotToDay(DAY1, badSlot);
        period.markUnavailable(badSlot);

        Schedule schedule = new Schedule(period);
        // c2 placed in unavailable slot
        Exam e2 = new Exam(c2, badSlot);
        ExamAssignment a2 = new ExamAssignment(bigRoom);
        a2.getAssignedStudents().add(s2);
        e2.addAssignment(a2);
        // c3 placed in good slot but tiny room (over capacity)
        Exam e3 = new Exam(c3, goodSlot);
        ExamAssignment a3 = new ExamAssignment(tinyRoom);
        a3.getAssignedStudents().add(s1);
        a3.getAssignedStudents().add(s2);
        e3.addAssignment(a3);
        schedule.getExams().add(e2);
        schedule.getExams().add(e3);

        // data lists all three courses — c1 is missing from schedule
        ImportedData data = importedData(List.of(c1, c2, c3), List.of(tinyRoom, bigRoom));

        ValidationReport report = checker.check(schedule, data, new SchedulingOptions());
        assertFalse(report.isValid());

        // c1 missing → FR8
        assertTrue(report.byRule("FR8").stream().anyMatch(v -> v.getMessage().contains("C1")));
        // c2 unavailable slot → FR8
        assertTrue(report.byRule("FR8").stream().anyMatch(v -> v.getMessage().contains("unavailable")));
        // c3 over capacity → FR8
        assertTrue(report.byRule("FR8").stream().anyMatch(v -> v.getMessage().contains("R_TINY")));
    }

    // =========================================================================
    // validate — sets the valid flag on the schedule
    // =========================================================================

    @Test
    void validate_validSchedule_setsValidTrueAndReturnsTrue() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = buildValidSchedule(period, List.of(c1), List.of(ts0), List.of(room));
        ImportedData data = importedData(List.of(c1), List.of(room));

        assertFalse(schedule.isValid(), "Valid flag should start as false");
        boolean result = checker.validate(schedule, data, new SchedulingOptions());
        assertTrue(result);
        assertTrue(schedule.isValid(), "validate should set the valid flag to true");
    }

    @Test
    void validate_invalidSchedule_setsValidFalseAndReturnsFalse() {
        Student s1 = student("S1");
        Course c1 = course("C1", s1);
        Course c2 = course("C2", s1); // c2 missing from schedule
        TimeSlot ts0 = slot(DAY1, 0, T0900);
        Classroom room = new Classroom("R1", 50);

        ExamPeriod period = new ExamPeriod(DAY1, 1);
        period.addSlotToDay(DAY1, ts0);

        Schedule schedule = buildValidSchedule(period, List.of(c1), List.of(ts0), List.of(room));
        ImportedData data = importedData(List.of(c1, c2), List.of(room));

        boolean result = checker.validate(schedule, data, new SchedulingOptions());
        assertFalse(result);
        assertFalse(schedule.isValid(), "validate should set the valid flag to false");
    }
}
