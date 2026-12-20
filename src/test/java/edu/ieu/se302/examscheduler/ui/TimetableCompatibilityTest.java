package edu.ieu.se302.examscheduler.ui;

import com.google.gson.JsonSyntaxException;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.persistence.*;
import edu.ieu.se302.examscheduler.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TimetableCompatibilityTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 7);
    private static final String LEGACY = """
            {
              "startDate":"2026-12-07","numberOfDays":1,
              "periodSlots":[
                {"date":"2026-12-07","slotIndex":1,"startTime":"09:00","available":true},
                {"date":"2026-12-07","slotIndex":2,"startTime":"11:00","available":false}],
              "exams":[{"courseCode":"A","date":"2026-12-07","slotIndex":1,"startTime":"09:00",
                "assignments":[{"classroomId":"%s","capacity":10,"buildingBlock":"%s","floor":%d,
                                "studentIds":["S0"]}]}]
            }
            """;

    @TempDir Path dir;
    private final ScheduleRepository repo = new ScheduleRepository();
    private final ConstraintChecker checker = new ConstraintChecker();

    private ImportedData data(String room) throws Exception {
        var importer = new DataImporter(new ClassroomFileParser(), new EnrollmentFileParser(),
                new ReferenceListParser());
        return importer.importFiles(new ImportRequest(
                Files.writeString(dir.resolve("rooms.csv"), "ID;Capacity\n" + room + ";10"),
                Files.writeString(dir.resolve("enrollment.txt"), "A\n[S0]"), null, null), null);
    }

    private Schedule open(String json) throws Exception {
        var loaded = repo.loadSchedule(Files.writeString(dir.resolve("input.json"), json));
        assertFalse(loaded.isValid());
        SchedulingInputs.prepareLoaded(loaded);
        return loaded;
    }

    private void validate(Schedule schedule, ImportedData data) {
        new SchedulingInputs(data, schedule.getExamPeriod(), new SchedulingOptions()).validate(schedule, checker);
    }

    @Test void oldRoomInferenceIsRepairedOnlyForPreviouslyRecognizedOpaqueIds() throws Exception {
        for (String room : List.of("R1", "R0", "A1-LAB", "C203", "R00")) {
            var inputs = data(room);
            String expected = inputs.classrooms().getFirst().getBuildingBlock();
            var schedule = open(LEGACY.formatted(room, room.substring(0, 1), Character.digit(room.charAt(1), 10)));
            validate(schedule, inputs);
            var actual = schedule.getExams().getFirst().getAssignments().getFirst().getClassroom();
            assertEquals(expected, actual.getBuildingBlock());
            Path output = dir.resolve("converted.json");
            repo.saveSchedule(schedule, output);
            validate(open(Files.readString(output)), inputs);
        }
    }

    @Test void migrationCannotHideWrongCapacityRoomLocationOrEnrollment() throws Exception {
        var inputs = data("R1");
        String original = LEGACY.formatted("R1", "R", 1);
        for (String changed : List.of(original.replace("10,", "9,"), original.replace("R1", "R2"),
                original.replace("S0", "S1"), LEGACY.formatted("R1", "B", 1), LEGACY.formatted("R1", "R", 2),
                original.replaceFirst("\\{", "{\"restrictions\":[],"),
                original.replaceFirst("\\{", "{\"formatVersion\":2,"))) {
            var loaded = open(changed);
            assertThrows(IllegalStateException.class, () -> validate(loaded, inputs));
            assertFalse(loaded.isValid());
        }
        var wrong = open(LEGACY.formatted("C203", "D", 2));
        assertThrows(IllegalStateException.class, () -> validate(wrong, data("C203")));
    }

    @Test void flagOnlyTimetablesSurviveApplyReopenAndResave() throws Exception {
        String json = LEGACY.formatted("C203", "C", 2);
        var loaded = open(json);
        var accepted = loaded.getExamPeriod();
        var draft = Availability.from(accepted);
        assertFalse(draft.allows(DATE, LocalTime.of(11, 0)));
        assertTrue(draft.allows(DATE, LocalTime.of(11, 15)));
        var applied = new ExamPeriod(accepted);
        applied.setRestrictions(draft.restrictions());
        assertTrue(SchedulingInputs.samePeriod(accepted, applied));
        var snapshot = new SchedulingInputs(data("C203"), applied, new SchedulingOptions());
        var reopened = open(json);
        snapshot.validate(reopened, checker);
        var output = dir.resolve("resaved.json");
        repo.saveSchedule(reopened, output);
        snapshot.validate(open(Files.readString(output)), checker);
        draft.block(TimeRange.parse(DATE, "11:30", "12:00"));
        applied.setRestrictions(draft.restrictions());
        assertFalse(SchedulingInputs.samePeriod(accepted, applied));
    }

    @Test void noncanonicalSavedIdsAreRejectedBeforeAdoption() {
        for (String id : List.of("\u2003", "S0\u00a0", "S\u200b0")) {
            assertThrows(IllegalArgumentException.class, () -> open(LEGACY.formatted("C203", "C", 2)
                    .replace("S0", id)));
        }
    }

    @Test void repeatedJsonMembersAreRejectedInEveryObjectIncludingIgnoredFields() throws Exception {
        String json = LEGACY.formatted("C203", "C", 2);
        for (String changed : List.of(json.replace("\"numberOfDays\":1", "\"numberOfDays\":2,\"numberOfDays\":1"),
                json.replace("\"slotIndex\":1", "\"slotIndex\":900,\"slotIndex\":1"),
                json.replace("\"capacity\":10", "\"capacity\":9,\"cap\\u0061city\":10"),
                json.replaceFirst("\\{", "{\"extra\":[{\"value\":null,\"value\":1}],"))) {
            var ex = assertThrows(JsonSyntaxException.class, () -> open(changed));
            assertTrue(ex.getMessage().contains("Duplicate JSON field"));
        }
        validate(open(json), data("C203"));
    }

    @Test void unknownFormatVersionDoesNotEnableLegacyMigration() {
        var json = LEGACY.formatted("R1", "R", 1).replaceFirst("\\{", "{\"formatVersion\":999,");
        assertThrows(IllegalArgumentException.class, () -> open(json));
    }
}
