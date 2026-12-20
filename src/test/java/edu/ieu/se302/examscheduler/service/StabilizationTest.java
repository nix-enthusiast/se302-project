package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.persistence.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class StabilizationTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 7);
    private final ConstraintChecker checker = new ConstraintChecker();
    private final SchedulerEngine engine = new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), checker);
    private final ScheduleRepository files = new ScheduleRepository();
    @TempDir Path dir;

    private ImportedData data(int[] seats, int... sizes) {
        List<Classroom> rooms = new ArrayList<>();
        for (int capacity : seats) rooms.add(new Classroom("R" + rooms.size(), capacity));
        List<Course> courses = new ArrayList<>();
        List<Student> students = new ArrayList<>();
        for (int size : sizes) {
            Course course = new Course("C" + courses.size());
            courses.add(course);
            for (int i = 0; i < size; i++) {
                Student student = new Student("S" + students.size());
                students.add(student);
                course.addStudent(student);
            }
        }
        return new ImportedData(rooms, courses, students, Set.of(), Set.of(), null, null, null, null);
    }

    private ExamPeriod period(int... hours) {
        ExamPeriod period = new ExamPeriod(DATE, 1);
        int index = 1;
        for (int hour : hours) period.addSlotToDay(DATE, new TimeSlot(DATE, index++, LocalTime.of(hour, 0)));
        return period;
    }

    private Schedule generate(ImportedData data, ExamPeriod period) {
        SchedulingResult result = engine.generate(data, period, null, null);
        assertNotNull(result.candidate, () -> result.reasons.toString());
        assertTrue(checker.validate(result.candidate, data, null));
        return result.candidate;
    }

    @Test void rosterMustComeFromImportEvenWhenCourseCodeMatches() {
        ImportedData source = data(new int[]{2}, 1);
        ImportedData substitute = data(new int[]{2}, 2);
        Schedule wrong = generate(substitute, period(9));
        assertFalse(checker.validate(wrong, source, null));
        assertFalse(checker.validate(generate(data(new int[]{3}, 1), period(9)), source, null));
    }

    @Test void availableCloneCannotOverrideBlockedTimeOrMissingCalendar() {
        ImportedData source = data(new int[]{2}, 1);
        var original = generate(source, period(9));
        for (ExamPeriod invalid : Arrays.asList(null, period(9))) {
            if (invalid != null) invalid.markUnavailable(invalid.getAllAvailableSlots().getFirst());
            Schedule clone = new Schedule(invalid);
            clone.getExams().addAll(original.getExams());
            assertFalse(checker.validate(clone, source, null));
        }
        TimeSlot slot = original.getExams().getFirst().getTimeSlot();
        slot.setDate(null);
        assertFalse(checker.validate(original, source, null));
        slot.setDate(DATE);
        slot.setStartTime(null);
        assertFalse(checker.validate(original, source, null));
    }

    @Test void invalidPeriodIsNeitherAProofNorAnExhaustiveEnumeration() {
        var source = data(new int[]{2}, 1);
        var invalid = period(9, 10);
        var pre = engine.preCheck(source, invalid, null);
        assertTrue(pre.invalidPeriod);
        assertFalse(pre.provenInfeasible);
        var result = engine.generate(source, invalid, null, null);
        assertNull(result.candidate);
        assertTrue(result.feasibility.invalidPeriod);
        var alternatives = engine.generateAlternatives(source, invalid, null, 5, null);
        assertFalse(alternatives.exhaustive);
        assertTrue(alternatives.alternatives.isEmpty());
        assertEquals(pre.findings, alternatives.inputErrors);
    }

    @Test void finalCalendarDayCanEndAtMidnightWithoutOverflow() {
        var source = data(new int[]{1}, 1);
        var last = new ExamPeriod(LocalDate.MAX, 1);
        last.addSlotToDay(LocalDate.MAX, new TimeSlot(LocalDate.MAX, 1, LocalTime.of(22, 0)));
        var schedule = generate(source, last);
        assertTrue(engine.filterByFreeInterval(List.of(schedule), LocalDate.MAX.atTime(23, 0),
                java.time.LocalDateTime.MAX).isEmpty());
        last.setNumberOfDays(2);
        assertTrue(engine.preCheck(source, last, null).invalidPeriod);
    }

    @Test void exactPackingAndOneMoreStudentRecoverAllFeasiblePlacements() {
        int[] seats = {21, 21, 4, 8, 20, 16, 21, 18, 5, 2, 19, 15, 5, 16, 17, 21, 4};
        var five = data(seats, 77, 61, 27, 29, 39);
        var one = generate(five, period(9));
        assertEquals(233, one.getExams().stream().flatMap(e -> e.getAssignments().stream())
                .mapToInt(ExamAssignment::getAssignedCount).sum());
        var six = data(seats, 77, 61, 27, 29, 39, 1);
        generate(six, period(9, 11));
        var alternatives = engine.generateAlternatives(six, period(9, 11), null, 100, null);
        assertTrue(alternatives.exhaustive);
        assertEquals(62, alternatives.alternatives.size());
    }

    @Test void cappedSubsetDoesNotProveFailureOrStopOtherSlots() {
        // Two odd demands cannot exactly fill even rooms, but separate slots are feasible.
        int[] even = IntStream.rangeClosed(1, 30).map(i -> 2 * i).toArray();
        var source = data(even, 465, 465);
        var one = engine.generate(source, period(9), null, null);
        assertEquals(SchedulingResult.FailureKind.SEARCH_LIMIT_REACHED, one.failureKind);
        var many = engine.generateAlternatives(source, period(9, 11), null, 10, null);
        assertFalse(many.exhaustive);
        assertEquals(2, many.alternatives.size());
        generate(source, period(9, 11));
    }

    @Test void capacityArithmeticSurvivesIntegerBoundary() {
        var source = data(new int[]{Integer.MAX_VALUE, 1}, 1);
        assertEquals(2147483648L, source.totalCapacity());
        generate(source, period(9));
    }

    @Test void cancellationDuringGraphAndRoomSearchDoesNotReportInfeasibility() {
        int[] even = IntStream.rangeClosed(1, 30).map(i -> 2 * i).toArray();
        var source = data(even, 465, 465);
        AtomicInteger calls = new AtomicInteger();
        var stopped = engine.generate(source, period(9), null, () -> calls.incrementAndGet() >= 50);
        assertEquals(SchedulingResult.FailureKind.CANCELLED, stopped.failureKind);
        calls.set(0);
        boolean[] limited = {false};
        assertTrue(new RoomAssigner().assignSlot(source.courses(), source.classrooms(), false,
                RoomPreference.MIN_WASTE, limited, () -> calls.incrementAndGet() >= 20).isEmpty());
        assertTrue(limited[0]);
        assertEquals(20, calls.get());
    }

    @Test void nestedChangesInvalidateOutputsAndPreserveExistingFiles() throws Exception {
        var source = data(new int[]{1}, 1);
        var schedule = generate(source, period(9));
        Path output = dir.resolve("existing.json");
        files.saveSchedule(schedule, output);
        String before = Files.readString(output);
        schedule.getExams().getFirst().getAssignments().getFirst().getAssignedStudents().clear();
        assertFalse(schedule.isValid());
        assertThrows(IllegalStateException.class, () -> files.saveSchedule(schedule, output));
        assertThrows(IllegalStateException.class, () -> files.exportToCsv(schedule, output));
        assertEquals(before, Files.readString(output));
    }

    @Test void oneBasedCsvAndFailedReplacementLeaveNoPartialFile() throws Exception {
        var schedule = generate(data(new int[]{1}, 1), period(9));
        Path output = Files.writeString(dir.resolve("existing.csv"), "old");
        files.exportToCsv(schedule, output);
        assertTrue(Files.readAllLines(output).getLast().startsWith("\"2026-12-07\",1,\"09:00\""));
        Path folder = Files.createDirectory(dir.resolve("occupied"));
        Path kept = Files.writeString(folder.resolve("original"), "kept");
        assertThrows(UncheckedIOException.class, () -> files.saveSchedule(schedule, folder));
        assertEquals("kept", Files.readString(kept));
        try (var paths = Files.list(dir)) {
            assertEquals(2, paths.count());
        }
    }

    @Test void strictIdentifiersAndHeadersReportTheOffendingLine() throws Exception {
        var rooms = new ClassroomFileParser();
        var refs = new ReferenceListParser();
        var enrollments = new EnrollmentFileParser();
        Path file = dir.resolve("input");
        Files.writeString(file, "C201;3\nD402;50");
        assertEquals(1, assertThrows(FileFormatException.class, () -> rooms.parse(file)).getLineNumber());
        Files.writeString(file, "\uFEFFID;Capacity\nA1unknown;1\nB203;2");
        assertNull(rooms.parse(file).getFirst().getBuildingBlock());
        assertEquals(2, rooms.parse(file).getLast().getFloor());
        Files.writeString(file, "StudentID\nAda;1");
        assertThrows(FileFormatException.class, () -> refs.parseStudentIds(file));
        Files.writeString(file, "Code\nA\nA;1");
        assertThrows(FileFormatException.class, () -> refs.parsePriorities(file));
        Files.writeString(file, "A\n['s1' 's2']");
        assertEquals(2, assertThrows(FileFormatException.class,
                () -> enrollments.parse(file, Set.of(), Set.of())).getLineNumber());
    }

    @Test void cancellationWhilePreparingDefaultsLeavesCalendarIntact() {
        var calendar = new ExamPeriod(DATE, 10);
        var calls = new AtomicInteger();
        var result = engine.generate(data(new int[]{1}, 1), calendar, null, () -> calls.incrementAndGet() >= 15);
        assertEquals(SchedulingResult.FailureKind.CANCELLED, result.failureKind);
        assertTrue(calendar.getSlotsByDay().isEmpty());
    }

    @Test void strictJsonRejectsOmittedAvailabilityAndMalformedSyntax() throws Exception {
        var schedule = generate(data(new int[]{1}, 1), period(9));
        Path file = dir.resolve("input.json");
        files.saveSchedule(schedule, file);
        String saved = Files.readString(file);
        Files.writeString(file, saved.replace("\"available\"", "\"ignored\""));
        assertThrows(IllegalArgumentException.class, () -> files.loadSchedule(file));
        Files.writeString(file, "/* unsupported */" + saved);
        assertThrows(com.google.gson.JsonSyntaxException.class, () -> files.loadSchedule(file));
    }
}
