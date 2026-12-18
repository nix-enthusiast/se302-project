package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.persistence.ClassroomFileParser;
import edu.ieu.se302.examscheduler.persistence.EnrollmentFileParser;
import edu.ieu.se302.examscheduler.persistence.ReferenceListParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link SchedulerEngine} (Design Document 9.4, 9.7, 9.8a,
 * 9.10; FR5–FR10 of the submitted SRS).
 *
 * <p>Every successful result is re-checked with
 * {@link ConstraintChecker#check}, and the cross-check hook makes the engine
 * confirm each placement with {@link ConstraintChecker#canPlace}.</p>
 *
 * <p>Owner: Hüseyin</p>
 */
class SchedulerEngineTest {

    /** A Monday, so the first five days are weekdays. */
    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 11);

    private final ConstraintChecker checker = new ConstraintChecker();

    // =========================================================================
    // Helpers
    // =========================================================================

    private SchedulerEngine engine() {
        SchedulerEngine e = new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), checker);
        e.setCrossCheckPlacements(true);
        return e;
    }

    private static Path resource(String path) {
        var url = SchedulerEngineTest.class.getClassLoader().getResource(path);
        assertNotNull(url, "Test resource not found: " + path);
        try {
            return Path.of(url.toURI());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static ImportedData load(String dataSet) throws Exception {
        DataImporter importer = new DataImporter(
                new ClassroomFileParser(), new EnrollmentFileParser(), new ReferenceListParser());
        return importer.importFiles(new ImportRequest(
                resource("data/" + dataSet + "/classrooms.txt"),
                resource("data/" + dataSet + "/enrollments.txt"), null, null), null);
    }

    private static ImportedData data(List<Course> courses, List<Classroom> rooms) {
        Set<Student> students = new HashSet<>();
        for (Course c : courses) students.addAll(c.getEnrolledStudents());
        return new ImportedData(rooms, courses, new ArrayList<>(students), Set.of(), Set.of(),
                null, null, null, null);
    }

    private static Course course(String code, Student... students) {
        Course c = new Course(code);
        for (Student s : students) c.addStudent(s);
        return c;
    }

    private static Course course(String code, int size) {
        Course c = new Course(code);
        for (int i = 0; i < size; i++) c.addStudent(new Student(code + "_" + i));
        return c;
    }

    /** A period with explicitly configured slots on every day. */
    private static ExamPeriod period(LocalDate start, int days, LocalTime... starts) {
        ExamPeriod p = new ExamPeriod(start, days);
        for (int d = 0; d < days; d++) {
            LocalDate date = start.plusDays(d);
            for (int i = 0; i < starts.length; i++) p.addSlotToDay(date, new TimeSlot(date, i + 1, starts[i]));
        }
        return p;
    }

    private void assertValid(SchedulingResult r, ImportedData data, SchedulingOptions opts) {
        assertEquals(SchedulingResult.Status.SUCCESS, r.status, String.valueOf(r.reasons));
        assertNotNull(r.candidate);
        assertNull(r.failureKind);
        assertEquals(data.courses().size(), r.candidate.getExams().size());
        ValidationReport report = checker.check(r.candidate, data, opts);
        assertTrue(report.isValid(), report.summary() + " " + report.getViolations());
    }

    // =========================================================================
    // Default slots
    // =========================================================================

    @Test
    void periodWithoutSlots_getsDefaultSlots() {
        ExamPeriod p = new ExamPeriod(LocalDate.of(2027, 1, 15), 2);   // Friday, Saturday

        assertTrue(SchedulerEngine.fillDefaultSlotsIfEmpty(p));

        List<TimeSlot> friday = p.getSlotsByDay().get(LocalDate.of(2027, 1, 15));
        List<TimeSlot> saturday = p.getSlotsByDay().get(LocalDate.of(2027, 1, 16));
        assertEquals(5, friday.size());
        assertEquals(LocalTime.of(9, 0), friday.get(0).getStartTime());
        assertEquals(LocalTime.of(17, 0), friday.get(4).getStartTime());
        assertEquals(4, saturday.size());
        assertEquals(LocalTime.of(10, 0), saturday.get(0).getStartTime());
        assertEquals(LocalTime.of(16, 0), saturday.get(3).getStartTime());
        assertEquals(DayOfWeek.SATURDAY, saturday.get(0).getDate().getDayOfWeek());
    }

    @Test
    void configuredPeriod_isNotChangedByDefaults() {
        ExamPeriod p = period(MONDAY, 2, LocalTime.of(10, 0));

        assertFalse(SchedulerEngine.fillDefaultSlotsIfEmpty(p));
        assertEquals(1, p.getSlotsByDay().get(MONDAY).size());
    }

    // =========================================================================
    // Generation with the reference data sets
    // =========================================================================

    @Test
    void feasibleData_fiveDays_isProvenInfeasible() throws Exception {
        ImportedData data = load("feasible");

        SchedulingResult r = engine().generate(data, new ExamPeriod(MONDAY, 5), new SchedulingOptions(), () -> false);

        assertEquals(SchedulingResult.Status.NO_TIMETABLE, r.status);
        assertEquals(SchedulingResult.FailureKind.PROVEN_INFEASIBLE, r.failureKind);
        assertNull(r.candidate, "no invalid timetable may be returned (FR18)");
        assertFalse(r.unscheduledCourses.isEmpty());
        assertEquals("No valid timetable exists for this exam period.", r.reasons.get(0));
        assertTrue(r.feasibility.provenInfeasible);
    }

    @Test
    void feasibleData_tenDays_producesValidTimetable() throws Exception {
        ImportedData data = load("feasible");
        SchedulingOptions opts = new SchedulingOptions();

        SchedulingResult r = engine().generate(data, new ExamPeriod(MONDAY, 10), opts, () -> false);

        assertValid(r, data, opts);
        assertFalse(r.candidate.isValid(), "only ConstraintChecker may set the valid flag (ASM-08)");
        assertTrue(checker.validate(r.candidate, data, opts));
    }

    @Test
    void feasibleData_sixDays_isEnoughForTheCoreClique() throws Exception {
        ImportedData data = load("feasible");
        SchedulingOptions opts = new SchedulingOptions();

        assertValid(engine().generate(data, new ExamPeriod(MONDAY, 6), opts, () -> false), data, opts);
    }

    @Test
    void oversizedCourse_isProvenInfeasibleAndNamed() throws Exception {
        ImportedData data = load("infeasible-capacity");

        SchedulingResult r = engine().generate(data, new ExamPeriod(MONDAY, 10), new SchedulingOptions(), () -> false);

        assertEquals(SchedulingResult.FailureKind.PROVEN_INFEASIBLE, r.failureKind);
        assertEquals(1, r.unscheduledCourses.size());
        assertEquals("HUGE01", r.unscheduledCourses.get(0).getCourseCode());
        assertTrue(r.reasons.stream().anyMatch(s -> s.contains("HUGE01")));
    }

    // =========================================================================
    // Pre-check
    // =========================================================================

    @Test
    void preCheck_detectsCliqueLargerThanNonConsecutiveSlots() {
        // 4 courses, every pair shares its own student (so no student has more than 2 exams).
        List<Course> courses = new ArrayList<>();
        for (int i = 0; i < 4; i++) courses.add(new Course("C" + i));
        for (int i = 0; i < 4; i++) {
            for (int j = i + 1; j < 4; j++) {
                Student s = new Student("S" + i + j);
                courses.get(i).addStudent(s);
                courses.get(j).addStudent(s);
            }
        }
        ImportedData data = data(courses, List.of(new Classroom("R", 100)));
        // One day, five back-to-back slots: at most 3 are pairwise non-consecutive.
        ExamPeriod p = period(MONDAY, 1, LocalTime.of(9, 0), LocalTime.of(11, 0), LocalTime.of(13, 0),
                LocalTime.of(15, 0), LocalTime.of(17, 0));

        FeasibilityReport report = engine().preCheck(data, p, new SchedulingOptions());

        assertTrue(report.provenInfeasible);
        assertEquals(4, report.cliqueSize);
        assertEquals(3, report.independentSlotCapacity);
    }

    @Test
    void preCheck_passesForFeasiblePeriod() throws Exception {
        FeasibilityReport report = engine().preCheck(load("feasible"), new ExamPeriod(MONDAY, 10), null);

        assertFalse(report.provenInfeasible);
        assertTrue(report.findings.isEmpty());
        assertEquals(11, report.cliqueSize);
    }

    @Test
    void preCheck_reportsPeriodWithoutAvailableSlots() {
        ImportedData data = data(List.of(course("A", 5)), List.of(new Classroom("R", 10)));
        ExamPeriod p = period(MONDAY, 1, LocalTime.of(9, 0));
        p.markUnavailable(p.getSlotsByDay().get(MONDAY).get(0));

        FeasibilityReport report = engine().preCheck(data, p, null);

        assertTrue(report.provenInfeasible);
    }

    @Test
    void preCheck_sameBlockAndFloor_usesLargestGroup() {
        Classroom a = new Classroom("A101", 40);
        a.setBuildingBlock("A");
        a.setFloor(1);
        Classroom b = new Classroom("B201", 40);
        b.setBuildingBlock("B");
        b.setFloor(2);
        ImportedData data = data(List.of(course("C", 60)), List.of(a, b));
        SchedulingOptions ofr1 = new SchedulingOptions();
        ofr1.setSameBlockAndFloor(true);

        assertFalse(engine().preCheck(data, new ExamPeriod(MONDAY, 1), new SchedulingOptions()).provenInfeasible);
        assertTrue(engine().preCheck(data, new ExamPeriod(MONDAY, 2), ofr1).provenInfeasible);
    }

    // =========================================================================
    // Search outcomes
    // =========================================================================

    @Test
    void searchThatFindsNothing_isReportedHonestly() {
        // Pre-checks pass (enough seats overall), but a 30-student course needs the
        // 40-seat room, so each slot can hold only one of the three courses.
        List<Course> courses = List.of(course("A", 30), course("B", 30), course("C", 30));
        ImportedData data = data(courses, List.of(new Classroom("R40", 40), new Classroom("R20", 20)));
        ExamPeriod p = period(MONDAY, 1, LocalTime.of(9, 0), LocalTime.of(13, 0));

        SchedulingResult r = engine().generate(data, p, new SchedulingOptions(), () -> false);

        assertEquals(SchedulingResult.Status.NO_TIMETABLE, r.status);
        assertEquals(SchedulingResult.FailureKind.SEARCH_COMPLETED_NO_RESULT, r.failureKind);
        assertFalse(r.feasibility.provenInfeasible);
        assertNull(r.candidate);
        assertEquals("No valid timetable was found.", r.reasons.get(0));
        assertEquals(1, r.unscheduledCourses.size());
        assertTrue(r.reasons.get(1).contains("classroom seats"), r.reasons.get(1));
    }

    @Test
    void nodeLimit_stopsTheSearch() throws Exception {
        SchedulingOptions opts = new SchedulingOptions();
        opts.setMaxSearchNodes(1);

        SchedulingResult r = engine().generate(load("feasible"), new ExamPeriod(MONDAY, 10), opts, () -> false);

        assertEquals(SchedulingResult.FailureKind.SEARCH_LIMIT_REACHED, r.failureKind);
        assertNull(r.candidate);
        assertFalse(r.unscheduledCourses.isEmpty());
        assertTrue(r.reasons.get(0).contains("stopped before all possibilities were checked"));
    }

    @Test
    void cancellation_returnsCancelledWithoutTimetable() throws Exception {
        SchedulingResult r = engine().generate(load("feasible"), new ExamPeriod(MONDAY, 10),
                new SchedulingOptions(), () -> true);

        assertEquals(SchedulingResult.FailureKind.CANCELLED, r.failureKind);
        assertNull(r.candidate);
        assertTrue(r.unscheduledCourses.isEmpty());
    }

    // =========================================================================
    // Rules
    // =========================================================================

    @Test
    void studentRules_areRespectedOnATightDay() {
        // One student takes three courses; one day with slots 9, 11, 13, 15, 17.
        // Only two exams fit on a day, so the third goes to day 2.
        Student s = new Student("S1");
        List<Course> courses = List.of(course("A", s), course("B", s), course("C", s));
        ImportedData data = data(courses, List.of(new Classroom("R", 10)));
        ExamPeriod p = period(MONDAY, 2, LocalTime.of(9, 0), LocalTime.of(11, 0), LocalTime.of(13, 0),
                LocalTime.of(15, 0), LocalTime.of(17, 0));
        SchedulingOptions opts = new SchedulingOptions();

        SchedulingResult r = engine().generate(data, p, opts, () -> false);

        assertValid(r, data, opts);
        Set<LocalDate> days = new HashSet<>();
        for (Exam e : r.candidate.getExams()) days.add(e.getTimeSlot().getDate());
        assertEquals(2, days.size());
    }

    @Test
    void unavailableSlots_areNeverUsed() throws Exception {
        ImportedData data = load("feasible");
        ExamPeriod p = new ExamPeriod(MONDAY, 10);
        SchedulerEngine.fillDefaultSlotsIfEmpty(p);
        for (TimeSlot t : p.getSlotsByDay().get(MONDAY)) p.markUnavailable(t);           // whole first day
        p.markUnavailable(p.getSlotsByDay().get(MONDAY.plusDays(1)).get(0));             // Tuesday 09:00
        SchedulingOptions opts = new SchedulingOptions();

        SchedulingResult r = engine().generate(data, p, opts, () -> false);

        assertValid(r, data, opts);
        for (Exam e : r.candidate.getExams()) {
            assertTrue(e.getTimeSlot().isAvailable());
            assertNotEquals(MONDAY, e.getTimeSlot().getDate());
        }
    }

    @Test
    void sameBlockAndFloor_option_isRespected() {
        List<Classroom> rooms = new ArrayList<>();
        String[] blocks = {"A", "B"};
        for (String block : blocks) {
            for (int floor = 1; floor <= 2; floor++) {
                for (int k = 1; k <= 2; k++) {
                    Classroom r = new Classroom(block + floor + "0" + k, 30);
                    r.setBuildingBlock(block);
                    r.setFloor(floor);
                    rooms.add(r);
                }
            }
        }
        List<Course> courses = new ArrayList<>();
        for (int i = 0; i < 6; i++) courses.add(course("C" + i, 45));
        ImportedData data = data(courses, rooms);
        SchedulingOptions opts = new SchedulingOptions();
        opts.setSameBlockAndFloor(true);

        SchedulingResult r = engine().generate(data, new ExamPeriod(MONDAY, 2), opts, () -> false);

        assertValid(r, data, opts);
    }

    @Test
    void emptyCourseList_givesEmptyTimetable() {
        ImportedData data = data(List.of(), List.of(new Classroom("R", 10)));

        SchedulingResult r = engine().generate(data, new ExamPeriod(MONDAY, 1), null, null);

        assertEquals(SchedulingResult.Status.SUCCESS, r.status);
        assertTrue(r.candidate.getExams().isEmpty());
    }

    @Test
    void missingInput_isRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> engine().generate(null, new ExamPeriod(MONDAY, 1), null, null));
        assertThrows(IllegalArgumentException.class,
                () -> engine().generate(data(List.of(), List.of()), null, null, null));
    }

    // =========================================================================
    // OFR3: alternatives and free intervals
    // =========================================================================

    @Test
    void alternatives_areValidAndDistinct() throws Exception {
        ImportedData data = load("feasible");

        AlternativeSearchResult alts = engine().generateAlternatives(data, new ExamPeriod(MONDAY, 10),
                new SchedulingOptions(), 4, () -> false);

        assertEquals(4, alts.alternatives.size());
        assertFalse(alts.exhaustive);
        Set<String> fingerprints = new HashSet<>();
        for (Schedule s : alts.alternatives) {
            assertTrue(s.isValid());
            StringBuilder sb = new StringBuilder();
            for (Exam e : s.getExams()) {
                sb.append(e.getCourse().getCourseCode()).append('@')
                        .append(e.getTimeSlot().getDate()).append(e.getTimeSlot().getStartTime()).append(';');
            }
            fingerprints.add(sb.toString());
        }
        assertEquals(4, fingerprints.size(), "alternatives must differ in at least one slot");
    }

    @Test
    void alternatives_exhaustiveWhenAllAreFound() {
        // Two independent courses and two slots, but the only room holds one course per slot,
        // so exactly two timetables exist: (A 09:00, B 13:00) and (A 13:00, B 09:00).
        List<Course> courses = List.of(course("A", 10), course("B", 10));
        ImportedData data = data(courses, List.of(new Classroom("R", 10)));
        ExamPeriod p = period(MONDAY, 1, LocalTime.of(9, 0), LocalTime.of(13, 0));

        AlternativeSearchResult alts = engine().generateAlternatives(data, p, new SchedulingOptions(), 10, null);

        assertEquals(2, alts.alternatives.size());
        assertTrue(alts.exhaustive);
    }

    @Test
    void filterByFreeInterval_dropsSchedulesWithExamsInTheInterval() {
        List<Course> courses = List.of(course("A", 10), course("B", 10));
        ImportedData data = data(courses, List.of(new Classroom("R", 10)));
        ExamPeriod p = period(MONDAY, 1, LocalTime.of(9, 0), LocalTime.of(13, 0));
        SchedulerEngine e = engine();
        List<Schedule> all = e.generateAlternatives(data, p, new SchedulingOptions(), 10, null).alternatives;

        // Both timetables use 09:00 and 13:00, so blocking 12:00-14:00 removes both,
        // and blocking 11:00-13:00 (end exclusive) removes neither.
        assertTrue(e.filterByFreeInterval(all, MONDAY.atTime(12, 0), MONDAY.atTime(14, 0)).isEmpty());
        assertEquals(2, e.filterByFreeInterval(all, MONDAY.atTime(11, 0), MONDAY.atTime(13, 0)).size());
        assertEquals(2, e.filterByFreeInterval(all, null, LocalDateTime.of(MONDAY, LocalTime.NOON)).size());
        assertTrue(e.filterByFreeInterval(null, null, null).isEmpty());
    }

    // =========================================================================
    // Optimization-goal safety (OFR2 not implemented — goals must stay unreachable)
    // =========================================================================

    /**
     * With the default {@link SchedulingOptions} the goal field is {@code null}, so
     * {@link SchedulerEngine} must never call any method on an {@link OptimizationGoal}
     * and must never invoke {@link edu.ieu.se302.examscheduler.service.ScheduleOptimizer}.
     *
     * <p>If this test fails it means either (a) the default options now include a stub
     * goal that throws, or (b) the engine started calling goal methods unconditionally.</p>
     */
    @Test
    void defaultOptions_goalIsNull_generationNeverCallsAnyOptimizationGoalMethod() throws Exception {
        SchedulingOptions opts = new SchedulingOptions();
        assertNull(opts.getGoal(), "default SchedulingOptions must have goal=null");

        // Run a full generation. Any call into a stub OptimizationGoal would throw
        // UnsupportedOperationException and surface here as a test failure.
        ImportedData d = load("feasible");
        SchedulingResult result = engine().generate(d, new ExamPeriod(MONDAY, 10), opts, () -> false);

        assertEquals(SchedulingResult.Status.SUCCESS, result.status,
                "generation with default options (goal=null) must succeed without touching any OptimizationGoal");
    }

    /**
     * When a goal IS set the engine reads {@link OptimizationGoal#roomPreference()} exactly
     * once (to pick the room-assignment strategy).  It never calls {@link OptimizationGoal#score}
     * — that is reserved for {@code ScheduleOptimizer}, which is not invoked by the engine.
     *
     * <p>This test documents the boundary: only {@code roomPreference()} is called by the
     * engine; the scorer and the optimizer are never touched during normal generation.</p>
     */
    @Test
    void engineReadsRoomPreferenceOnce_andNeverCallsScore_whenGoalIsSet() throws Exception {
        boolean[] roomPreferenceCalled = {false};
        boolean[] scoreCalled = {false};
        OptimizationGoal spy = new OptimizationGoal() {
            @Override public String getName() { return "spy"; }
            @Override public RoomPreference roomPreference() {
                roomPreferenceCalled[0] = true;
                return RoomPreference.MIN_WASTE;
            }
            @Override public double score(Schedule s) {
                scoreCalled[0] = true;
                return 0;
            }
        };

        SchedulingOptions opts = new SchedulingOptions();
        opts.setGoal(spy);

        ImportedData d = load("feasible");
        SchedulingResult result = engine().generate(d, new ExamPeriod(MONDAY, 10), opts, () -> false);

        assertEquals(SchedulingResult.Status.SUCCESS, result.status);
        assertTrue(roomPreferenceCalled[0],
                "SchedulerEngine must read goal.roomPreference() when a goal is configured");
        assertFalse(scoreCalled[0],
                "SchedulerEngine must never call goal.score() — ScheduleOptimizer is not invoked by the engine");
    }
}
