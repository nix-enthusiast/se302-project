package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link RelaxationPolicy} (Design Document 9.8b, FR7).
 *
 * <p>Owner: Hüseyin</p>
 */
class RelaxationPolicyTest {

    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 11);

    private final RelaxationPolicy policy = new RelaxationPolicy();
    private final SchedulerEngine engine =
            new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), new ConstraintChecker());

    /** 20 pairwise conflicting courses: a clique of 20, like the course sample data. */
    private static ImportedData cliqueOf20() {
        List<Course> courses = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            Course c = new Course(String.format("CourseCode_%02d", i));
            c.addStudent(new Student("Own_" + i));
            courses.add(c);
        }
        // Every pair shares a different student, so no student exceeds two exams.
        for (int i = 0; i < 20; i++) {
            for (int j = i + 1; j < 20; j++) {
                Student s = new Student("S" + i + "_" + j);
                courses.get(i).addStudent(s);
                courses.get(j).addStudent(s);
            }
        }
        List<Classroom> rooms = new ArrayList<>();
        for (int i = 1; i <= 10; i++) rooms.add(new Classroom(String.format("Classroom_%02d", i), 40));
        return new ImportedData(rooms, courses, List.of(), Set.of(), Set.of(), null, null, null, null);
    }

    @Test
    void cliqueFinding_suggestsEnoughDays_andTheyAreEnough() {
        ImportedData data = cliqueOf20();
        ExamPeriod period = new ExamPeriod(MONDAY, 5);           // Mon–Fri, 3 usable slots a day
        SchedulingResult failure = engine.generate(data, period, new SchedulingOptions(), () -> false);
        assertEquals(SchedulingResult.FailureKind.PROVEN_INFEASIBLE, failure.failureKind);

        List<RelaxationOption> options = policy.suggest(failure, period, data);

        assertFalse(options.isEmpty());
        RelaxationOption addDays = options.get(0);
        assertEquals(RelaxationOption.Type.ADD_DAY, addDays.type);
        assertEquals(2, addDays.count);                          // (20 - 15) / 3, rounded up
        assertNotNull(addDays.description);

        ExamPeriod copy = new ExamPeriod(period);
        policy.apply(copy, addDays);
        assertEquals(5, period.getNumberOfDays(), "the accepted period stays unchanged (ASM-10)");
        assertEquals(7, copy.getNumberOfDays());

        SchedulingResult retry = engine.generate(data, copy, new SchedulingOptions(), () -> false);
        assertEquals(SchedulingResult.Status.SUCCESS, retry.status, String.valueOf(retry.reasons));
        assertTrue(new ConstraintChecker().check(retry.candidate, data, new SchedulingOptions()).isValid());
    }

    @Test
    void addDay_copiesTheSlotsOfTheLastDay() {
        ExamPeriod period = new ExamPeriod(MONDAY, 1);
        period.addSlotToDay(MONDAY, new TimeSlot(MONDAY, 1, LocalTime.of(9, 0)));
        period.addSlotToDay(MONDAY, new TimeSlot(MONDAY, 2, LocalTime.of(14, 0)));
        RelaxationOption o = new RelaxationOption();
        o.type = RelaxationOption.Type.ADD_DAY;
        o.count = 2;

        policy.apply(period, o);

        assertEquals(3, period.getNumberOfDays());
        List<TimeSlot> wednesday = period.getSlotsByDay().get(MONDAY.plusDays(2));
        assertEquals(2, wednesday.size());
        assertEquals(LocalTime.of(14, 0), wednesday.get(1).getStartTime());
        assertEquals(MONDAY.plusDays(2), wednesday.get(0).getDate());
    }

    @Test
    void addDay_afterEmptyLastDay_getsDefaultSlots() {
        ExamPeriod period = new ExamPeriod(MONDAY, 2);
        period.addSlotToDay(MONDAY, new TimeSlot(MONDAY, 1, LocalTime.of(9, 0)));   // Tuesday has none
        RelaxationOption o = new RelaxationOption();
        o.type = RelaxationOption.Type.ADD_DAY;
        o.count = 1;

        policy.apply(period, o);

        assertEquals(5, period.getSlotsByDay().get(MONDAY.plusDays(2)).size());
    }

    @Test
    void addSlot_isSuggestedOnTheDayWithFewestSlots_andFitsTheWindow() {
        ExamPeriod period = new ExamPeriod(MONDAY, 2);
        period.addSlotToDay(MONDAY, new TimeSlot(MONDAY, 1, LocalTime.of(9, 0)));
        period.addSlotToDay(MONDAY, new TimeSlot(MONDAY, 2, LocalTime.of(11, 0)));
        LocalDate tuesday = MONDAY.plusDays(1);
        period.addSlotToDay(tuesday, new TimeSlot(tuesday, 1, LocalTime.of(9, 0)));
        SchedulingResult failure = new SchedulingResult();
        failure.status = SchedulingResult.Status.NO_TIMETABLE;
        failure.failureKind = SchedulingResult.FailureKind.SEARCH_COMPLETED_NO_RESULT;

        List<RelaxationOption> options = policy.suggest(failure, period, null);

        RelaxationOption slot = options.stream()
                .filter(o -> o.type == RelaxationOption.Type.ADD_SLOT).findFirst().orElseThrow();
        assertEquals(tuesday, slot.date);
        assertEquals(LocalTime.of(11, 0), slot.startTime);

        policy.apply(period, slot);
        assertEquals(2, period.getSlotsByDay().get(tuesday).size());
        assertEquals(2, period.getSlotsByDay().get(tuesday).get(1).getSlotIndex());
    }

    @Test
    void addSlot_isNotSuggestedWhenDaysAreFull() {
        ExamPeriod period = new ExamPeriod(MONDAY, 1);
        SchedulerEngine.fillDefaultSlotsIfEmpty(period);                  // 09:00 ... 17:00
        SchedulingResult failure = new SchedulingResult();
        failure.status = SchedulingResult.Status.NO_TIMETABLE;
        failure.failureKind = SchedulingResult.FailureKind.SEARCH_LIMIT_REACHED;

        List<RelaxationOption> options = policy.suggest(failure, period, null);

        assertEquals(1, options.size());
        assertEquals(RelaxationOption.Type.ADD_DAY, options.get(0).type);
        assertEquals(1, options.get(0).count);
    }

    @Test
    void overlappingSlot_isRejected() {
        ExamPeriod period = new ExamPeriod(MONDAY, 1);
        period.addSlotToDay(MONDAY, new TimeSlot(MONDAY, 1, LocalTime.of(9, 0)));
        RelaxationOption o = new RelaxationOption();
        o.type = RelaxationOption.Type.ADD_SLOT;
        o.date = MONDAY;
        o.startTime = LocalTime.of(10, 0);

        assertThrows(IllegalArgumentException.class, () -> policy.apply(period, o));
    }

    @Test
    void nothingIsSuggested_forSuccessCancellationOrOversizedCourse() {
        ExamPeriod period = new ExamPeriod(MONDAY, 3);
        SchedulingResult ok = new SchedulingResult();
        ok.status = SchedulingResult.Status.SUCCESS;
        SchedulingResult cancelled = new SchedulingResult();
        cancelled.status = SchedulingResult.Status.NO_TIMETABLE;
        cancelled.failureKind = SchedulingResult.FailureKind.CANCELLED;

        assertTrue(policy.suggest(ok, period, null).isEmpty());
        assertTrue(policy.suggest(cancelled, period, null).isEmpty());

        Course huge = new Course("HUGE");
        for (int i = 0; i < 50; i++) huge.addStudent(new Student("H" + i));
        ImportedData data = new ImportedData(List.of(new Classroom("R", 40)), List.of(huge), List.of(),
                Set.of(), Set.of(), null, null, null, null);
        SchedulingResult failure = engine.generate(data, period, new SchedulingOptions(), () -> false);
        assertTrue(policy.suggest(failure, period, data).isEmpty(), "more days cannot seat a too-large course");
    }

    @Test
    void studentLoad_drivesTheNumberOfDays() {
        // One student takes 7 courses; Mon–Tue allow 4 of them -> 2 more days are needed.
        Student s = new Student("Busy");
        List<Course> courses = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            Course c = new Course("C" + i);
            c.addStudent(s);
            courses.add(c);
        }
        ImportedData data = new ImportedData(List.of(new Classroom("R", 10)), courses, List.of(s),
                Set.of(), Set.of(), null, null, null, null);
        ExamPeriod period = new ExamPeriod(MONDAY, 2);
        SchedulingResult failure = engine.generate(data, period, new SchedulingOptions(), () -> false);

        RelaxationOption addDays = policy.suggest(failure, period, data).get(0);

        assertEquals(RelaxationOption.Type.ADD_DAY, addDays.type);
        assertEquals(2, addDays.count);
    }

    @Test
    void missingArguments_areRejected() {
        assertThrows(IllegalArgumentException.class, () -> policy.apply(null, new RelaxationOption()));
        assertThrows(IllegalArgumentException.class, () -> policy.apply(new ExamPeriod(MONDAY, 1), null));
        assertTrue(policy.suggest(null, new ExamPeriod(MONDAY, 1), null).isEmpty());
    }
}
