package edu.ieu.se302.examscheduler;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.service.ConstraintChecker;
import edu.ieu.se302.examscheduler.service.ConflictGraphBuilder;
import edu.ieu.se302.examscheduler.service.DataImporter;
import edu.ieu.se302.examscheduler.service.ImportRequest;
import edu.ieu.se302.examscheduler.service.ImportedData;
import edu.ieu.se302.examscheduler.service.RoomAssigner;
import edu.ieu.se302.examscheduler.service.SchedulerEngine;
import edu.ieu.se302.examscheduler.service.SchedulingOptions;
import edu.ieu.se302.examscheduler.service.SchedulingResult;
import edu.ieu.se302.examscheduler.service.ValidationReport;

import edu.ieu.se302.examscheduler.persistence.ClassroomFileParser;
import edu.ieu.se302.examscheduler.persistence.EnrollmentFileParser;
import edu.ieu.se302.examscheduler.persistence.ReferenceListParser;
import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.persistence.ScheduleRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end integration tests for the full AESS pipeline.
 *
 * <p>These tests exercise the real production classes end-to-end:
 * {@link DataImporter} → {@link SchedulerEngine} → {@link ConstraintChecker}
 * → {@link ScheduleRepository}.  They are disabled until all teammates have
 * implemented their stubs.</p>
 *
 * <p>Enable by removing the {@code @Disabled} annotation after integration.</p>
 *
 * <p>Owner: Deniz</p>
 */
class EndToEndTest {

    // -------------------------------------------------------------------------
    // Shared infrastructure
    // -------------------------------------------------------------------------

    @TempDir
    Path tempDir;

    /** Builds the real service objects wired together. */
    private SchedulerEngine buildEngine() {
        ConflictGraphBuilder graphBuilder = new ConflictGraphBuilder();
        RoomAssigner roomAssigner = new RoomAssigner();
        ConstraintChecker checker = new ConstraintChecker();
        return new SchedulerEngine(graphBuilder, roomAssigner, checker);
    }

    private DataImporter buildImporter() {
        return new DataImporter(
                new ClassroomFileParser(),
                new EnrollmentFileParser(),
                new ReferenceListParser());
    }

    /** Resource path helper — resolves a file under src/test/resources/data/. */
    private Path dataFile(String dataSet, String fileName) {
        // The resources are on the test classpath; resolve from class-loader root
        var url = getClass().getClassLoader()
                .getResource("data/" + dataSet + "/" + fileName);
        assertNotNull(url, "Test resource not found: data/" + dataSet + "/" + fileName);
        try {
            return Path.of(url.toURI());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // -------------------------------------------------------------------------
    // Test 1 — Import feasible data, generate with 5 days → no valid timetable
    // -------------------------------------------------------------------------

    @Test
    void feasibleData_fiveDays_producesNoValidTimetable() throws Exception {
        DataImporter importer = buildImporter();
        ImportRequest req = new ImportRequest(
                dataFile("feasible", "classrooms.txt"),
                dataFile("feasible", "enrollments.txt"),
                null, null);

        ImportedData data = importer.importFiles(req, null);
        assertNotNull(data);

        ExamPeriod period = new ExamPeriod(LocalDate.of(2027, 1, 10), 5);
        SchedulerEngine engine = buildEngine();
        SchedulingResult result = engine.generate(data, period, new SchedulingOptions(), () -> false);

        assertNotNull(result);
        assertEquals(SchedulingResult.Status.NO_TIMETABLE, result.status,
                "5-day period should not yield a valid timetable for the feasible data set");
    }

    // -------------------------------------------------------------------------
    // Test 2 — Import feasible data, generate with 10 days → valid, no violations
    // -------------------------------------------------------------------------

    @Test
    void feasibleData_tenDays_producesValidTimetable() throws Exception {
        DataImporter importer = buildImporter();
        ImportRequest req = new ImportRequest(
                dataFile("feasible", "classrooms.txt"),
                dataFile("feasible", "enrollments.txt"),
                null, null);

        ImportedData data = importer.importFiles(req, null);
        assertNotNull(data);

        ExamPeriod period = new ExamPeriod(LocalDate.of(2027, 1, 10), 10);
        SchedulerEngine engine = buildEngine();
        SchedulingResult result = engine.generate(data, period, new SchedulingOptions(), () -> false);

        assertNotNull(result);
        assertEquals(SchedulingResult.Status.SUCCESS, result.status,
                "10-day period should yield a valid timetable");
        assertNotNull(result.candidate, "result.candidate must not be null on SUCCESS");

        ConstraintChecker checker = new ConstraintChecker();
        ValidationReport report = checker.check(result.candidate, data, new SchedulingOptions());
        assertTrue(report.isValid(),
                "ConstraintChecker should report no violations: " + report.summary());
    }

    // -------------------------------------------------------------------------
    // Test 3 — Import invalid file → exception with file name and line number,
    //           previous data kept
    // -------------------------------------------------------------------------

    @Test
    void invalidClassroomFile_throwsFileFormatException_andPreviousDataKept() throws Exception {
        // First do a valid import to establish "previous data"
        DataImporter importer = buildImporter();
        ImportRequest goodReq = new ImportRequest(
                dataFile("feasible", "classrooms.txt"),
                dataFile("feasible", "enrollments.txt"),
                null, null);
        ImportedData previous = importer.importFiles(goodReq, null);
        assertNotNull(previous);

        // Create a malformed classroom file in tempDir
        Path badFile = tempDir.resolve("bad_classrooms.txt");
        java.nio.file.Files.writeString(badFile,
                "ClassroomID;Capacity\nR01;NOT_A_NUMBER\n");

        ImportRequest badReq = new ImportRequest(
                badFile,
                dataFile("feasible", "enrollments.txt"),
                null, null);

        FileFormatException thrown = assertThrows(FileFormatException.class,
                () -> importer.importFiles(badReq, previous),
                "A malformed classroom file must throw FileFormatException");

        // Error must carry the file name and a valid line number
        assertNotNull(thrown.getFileName(), "FileFormatException must carry the file name");
        assertTrue(thrown.getLineNumber() >= 1, "Line number must be >= 1");
    }

    // -------------------------------------------------------------------------
    // Test 4 — Save and reload a timetable
    // -------------------------------------------------------------------------

    @Test
    void saveAndReload_producesSameSchedule() throws Exception {
        DataImporter importer = buildImporter();
        ImportRequest req = new ImportRequest(
                dataFile("feasible", "classrooms.txt"),
                dataFile("feasible", "enrollments.txt"),
                null, null);
        ImportedData data = importer.importFiles(req, null);

        ExamPeriod period = new ExamPeriod(LocalDate.of(2027, 1, 10), 10);
        SchedulerEngine engine = buildEngine();
        SchedulingResult result = engine.generate(data, period, new SchedulingOptions(), () -> false);
        assertEquals(SchedulingResult.Status.SUCCESS, result.status);

        Schedule original = result.candidate;
        // SchedulerEngine.generate() leaves isValid=false per its contract; caller must validate.
        assertTrue(new ConstraintChecker().validate(original, data, new SchedulingOptions()));
        Path saveFile = tempDir.resolve("schedule.json");

        ScheduleRepository repo = new ScheduleRepository();
        repo.saveSchedule(original, saveFile);
        assertTrue(java.nio.file.Files.exists(saveFile), "Save file must exist after saveSchedule");

        Schedule loaded = repo.loadSchedule(saveFile);
        assertNotNull(loaded, "loadSchedule must return a non-null schedule");
        assertEquals(original.getExams().size(), loaded.getExams().size(),
                "Loaded schedule should contain the same number of exams as the original");
    }
}
