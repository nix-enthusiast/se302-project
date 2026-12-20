package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.*;
import edu.ieu.se302.examscheduler.persistence.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IdentityAndPeriodTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 7);
    private final DataImporter importer = new DataImporter(new ClassroomFileParser(),
            new EnrollmentFileParser(), new ReferenceListParser());
    private final ConstraintChecker checker = new ConstraintChecker();
    private final SchedulerEngine engine = new SchedulerEngine(new ConflictGraphBuilder(), new RoomAssigner(), checker);
    private final ScheduleRepository repository = new ScheduleRepository();
    @TempDir Path dir;

    private Path file(String name, String content) throws Exception {
        return Files.writeString(dir.resolve(name), content);
    }

    private ImportedData read(String enrollment) throws Exception {
        return importer.importFiles(new ImportRequest(file("rooms", "ID;Capacity\nC203;8\nC204;8"),
                file("enrollment", enrollment), null, null), null);
    }

    private ExamPeriod period(int... hours) {
        var p = new ExamPeriod(DATE, 1);
        int index = 1;
        for (int hour : hours) p.addSlotToDay(DATE, new TimeSlot(DATE, index++, LocalTime.of(hour, 0)));
        return p;
    }

    @Test void unicodePaddingCannotSplitAnIdentityOrBypassAConflict() throws Exception {
        var data = read("A\n[S1]\nB\n[\u2003'\u00a0S1\u2003'\u202f]");
        assertEquals(1, data.students().size());
        assertSame(data.courses().getFirst().getEnrolledStudents().getFirst(),
                data.courses().getLast().getEnrolledStudents().getFirst());
        assertNull(engine.generate(data, period(9), null, null).candidate);
        assertThrows(FileFormatException.class, () -> read("A\n[S1, S1\u2003]"));
        assertThrows(FileFormatException.class, () -> read("A\n[S1]\nA\u00a0\n[S2]"));
    }

    @Test void normalizedReferencesMatchWithoutChangingCaseOrLeadingZeros() throws Exception {
        Path rooms = file("rooms", "ID;Capacity\n\u2003C203\u00a0;8");
        Path enrollments = file("enroll", "\u00a0SE 302\u2003\n[001,1,'İpek',ipek]");
        Path ids = file("ids", "StudentID\n\u2003001\n1\nİpek\u00a0\nipek");
        Path codes = file("courses", "CourseCode;Priority\nSE 302\u202f;2");
        var data = importer.importFiles(new ImportRequest(rooms, enrollments, ids, codes), null);
        assertEquals("C203", data.classrooms().getFirst().getRoomId());
        assertEquals(4, data.students().size());
        assertEquals("SE 302", data.courses().getFirst().getCourseCode());
        assertEquals(2, data.courses().getFirst().getPriority());
        var schedule = engine.generate(data, period(9), null, null).candidate;
        assertTrue(checker.validate(schedule, data, null));
        Path output = dir.resolve("saved.json");
        repository.saveSchedule(schedule, output);
        assertTrue(checker.validate(repository.loadSchedule(output), data, null));
        Files.writeString(ids, "StudentID\n001\n001\u00a0");
        assertEquals(3, assertThrows(FileFormatException.class, () -> new ReferenceListParser()
                .parseStudentIds(ids)).getLineNumber());
        assertThrows(FileFormatException.class, () -> new ClassroomFileParser()
                .parse(file("rooms", "ID;Capacity\nC203;8\nC203\u2003;8")));
    }

    @Test void blankOrInvisibleIdentifiersFailBeforePublication() throws Exception {
        for (String value : List.of("\u2003", "\u00a0", "\u200b", "s\u200b1", "s\ufeff1")) {
            assertThrows(FileFormatException.class, () -> read("A\n['" + value + "']"));
            assertThrows(FileFormatException.class, () -> read(value + "\n[S1]"));
            assertThrows(FileFormatException.class, () -> new ClassroomFileParser()
                    .parse(file("classrooms", "ID;Capacity\n" + value + ";2")));
            assertThrows(FileFormatException.class, () -> new ReferenceListParser()
                    .parseStudentIds(file("students", "ID\n" + value)));
        }
        var data = read("A\n[S1]");
        var schedule = engine.generate(data, period(9), null, null).candidate;
        schedule.getExams().getFirst().getAssignments().getFirst().getClassroom().setRoomId("\u2003");
        assertFalse(checker.validate(schedule, data, null));
    }

    private void assertRejected(ImportedData data, ExamPeriod period, Schedule schedule) {
        assertTrue(engine.preCheck(data, period, null).invalidPeriod);
        assertNull(engine.generate(data, period, null, null).candidate);
        var result = engine.generateAlternatives(data, period, null, 10, null);
        assertFalse(result.exhaustive);
        assertFalse(result.inputErrors.isEmpty());
        assertTrue(result.alternatives.isEmpty());
        assertFalse(checker.validate(schedule, data, null));
        assertThrows(IllegalStateException.class, () -> repository.saveSchedule(schedule, dir.resolve("bad.json")));
        assertThrows(IllegalStateException.class, () -> repository.exportToCsv(schedule, dir.resolve("bad.csv")));
    }

    @Test void skippedNumbersCannotStandInForAnInterveningSlot() throws Exception {
        var data = read("A\n[S1]\nB\n[S1]");
        for (int base : List.of(0, 1)) {
            var p = period(9, 11, 13);
            var day = p.getSlotsByDay().get(DATE);
            for (int i = 0; i < day.size(); i++) day.get(i).setSlotIndex(i + base);
            p.markUnavailable(day.get(1));
            Schedule s = engine.generate(data, p, null, null).candidate;
            assertTrue(checker.validate(s, data, null));
            var output = dir.resolve("valid.json");
            repository.saveSchedule(s, output);
            assertEquals(List.of(1, 2, 3), repository.loadSchedule(output).getExamPeriod()
                    .getSlotsByDay().get(DATE).stream().map(TimeSlot::getSlotIndex).toList());
            day.remove(1);
            p.getUnavailableSlots().clear();
            day.getLast().setStartTime(LocalTime.of(11, 15));
            assertRejected(data, p, s);
        }
    }

    private ExamPeriod.Restriction rule(ExamPeriod.Kind kind, int start, int end) {
        return new ExamPeriod.Restriction(kind, DATE.toString(), start, end);
    }

    @Test void allEntryPointsRejectAvailabilityContradictions() throws Exception {
        var data = read("A\n[S1]");
        var p = period(9, 11, 13);
        var schedule = engine.generate(data, p, null, null).candidate;
        for (var block : List.of(rule(ExamPeriod.Kind.DAY, 0, 1440), rule(ExamPeriod.Kind.SLOT, 540, 540),
                rule(ExamPeriod.Kind.RANGE, 659, 660),
                new ExamPeriod.Restriction(ExamPeriod.Kind.DAY, DATE.plusDays(1).toString(), 0, 1440))) {
            p.setRestrictions(List.of(block));
            assertRejected(data, p, schedule);
        }
    }

    @Test void explicitExceptionOverridesOnlyAnIntervalAndEndpointsAreHalfOpen() throws Exception {
        var data = read("A\n[S1]");
        var p = period(9, 11, 13);
        var range = rule(ExamPeriod.Kind.RANGE, 660, 780);
        var exception = rule(ExamPeriod.Kind.EXCEPTION, 660, 660);
        p.setRestrictions(List.of(range, exception));
        assertEquals(3, engine.generateAlternatives(data, p, null, 10, null).alternatives.size());
        p.setRestrictions(List.of(range, exception, rule(ExamPeriod.Kind.SLOT, 660, 660)));
        assertTrue(engine.preCheck(data, p, null).invalidPeriod);
        assertEquals(List.of(LocalTime.of(9, 0), LocalTime.of(13, 0)),
                p.getAllAvailableSlots().stream().map(TimeSlot::getStartTime).toList());
        var blocked = p.getSlotsByDay().get(DATE).get(1);
        assertEquals(LocalTime.of(11, 0), blocked.getStartTime());
        p.markUnavailable(blocked);
        assertFalse(engine.preCheck(data, p, null).invalidPeriod);
        assertEquals(2, engine.generateAlternatives(data, p, null, 10, null).alternatives.size());
    }

    @Test void retryCannotReintroduceAnUnavailableInterval() {
        var p = period(9);
        var policy = new RelaxationPolicy();
        var proposed = policy.suggestSlot(p, (date, start) -> true);
        assertEquals(LocalTime.of(11, 0), proposed.startTime);
        p.setRestrictions(List.of(rule(ExamPeriod.Kind.RANGE, 660, 720)));
        assertNull(policy.suggestSlot(p, (date, start) -> true));
        assertThrows(IllegalArgumentException.class, () -> policy.apply(p, proposed));
        p.setRestrictions(List.of(rule(ExamPeriod.Kind.DAY, 0, 1440)));
        assertTrue(p.getAllAvailableSlots().isEmpty());
        assertTrue(SchedulerEngine.availableSlots(new ExamPeriod(p)).isEmpty());
    }
}
