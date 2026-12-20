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

import edu.ieu.se302.examscheduler.model.Exam;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end integration tests for the full AESS pipeline.
 *
 * <p>These tests exercise the real production classes end-to-end:
 * {@link DataImporter} → {@link SchedulerEngine} → {@link ConstraintChecker}
 * → {@link ScheduleRepository}.</p>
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

        // Capture the state of previous data BEFORE the failed import attempt
        var contents = retained(previous);
        int prevCourseCount    = previous.courses().size();
        int prevRoomCount      = previous.classrooms().size();
        int prevStudentCount   = previous.students().size();
        Set<String> prevCodes  = new HashSet<>();
        for (var c : previous.courses()) prevCodes.add(c.getCourseCode());

        FileFormatException thrown = assertThrows(FileFormatException.class,
                () -> importer.importFiles(badReq, previous),
                "A malformed classroom file must throw FileFormatException");

        // Error must carry the file name and a valid line number
        assertNotNull(thrown.getFileName(), "FileFormatException must carry the file name");
        assertTrue(thrown.getLineNumber() >= 1, "Line number must be >= 1");

        // A20: previous ImportedData must be completely unchanged after a failed import
        assertEquals(prevCourseCount,  previous.courses().size(),    "courses must be unchanged");
        assertEquals(prevRoomCount,    previous.classrooms().size(),  "classrooms must be unchanged");
        assertEquals(prevStudentCount, previous.students().size(),    "students must be unchanged");
        Set<String> afterCodes = new HashSet<>();
        for (var c : previous.courses()) afterCodes.add(c.getCourseCode());
        assertEquals(prevCodes, afterCodes, "course codes must be unchanged");
        assertEquals(contents, retained(previous));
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

        // A20: every exam must have the same slot, rooms, and seated students after reload
        for (Exam origExam : original.getExams()) {
            String code = origExam.getCourse().getCourseCode();
            Exam loadedExam = loaded.getExamsByCourse(code);
            assertNotNull(loadedExam, "Course " + code + " missing after reload");
            assertEquals(origExam.getTimeSlot().getDate(),
                    loadedExam.getTimeSlot().getDate(),
                    "Slot date mismatch for " + code);
            assertEquals(origExam.getTimeSlot().getStartTime(),
                    loadedExam.getTimeSlot().getStartTime(),
                    "Slot time mismatch for " + code);
            // Same classrooms
            assertEquals(origExam.getTimeSlot().getSlotIndex(), loadedExam.getTimeSlot().getSlotIndex());
            assertEquals(memberships(origExam), memberships(loadedExam));
            Set<String> origRooms = new HashSet<>();
            for (var a : origExam.getAssignments()) origRooms.add(a.getClassroom().getRoomId());
            Set<String> loadedRooms = new HashSet<>();
            for (var a : loadedExam.getAssignments()) loadedRooms.add(a.getClassroom().getRoomId());
            assertEquals(origRooms, loadedRooms, "Room set mismatch for " + code);
            // Same seated students (by ID)
            Set<String> origStudents = new HashSet<>();
            for (var a : origExam.getAssignments())
                for (var s : a.getAssignedStudents()) origStudents.add(s.getStudentId());
            Set<String> loadedStudents = new HashSet<>();
            for (var a : loadedExam.getAssignments())
                for (var s : a.getAssignedStudents()) loadedStudents.add(s.getStudentId());
            assertEquals(origStudents, loadedStudents, "Student set mismatch for " + code);
        }
    }

    private static java.util.List<Object> retained(ImportedData data) {
        return java.util.List.of(
                data.classrooms().stream().map(r -> java.util.Arrays.asList(
                        r.getRoomId(), r.getCapacity(), r.getBuildingBlock(), r.getFloor())).toList(),
                data.courses().stream().map(c -> java.util.Arrays.asList(c.getCourseCode(), c.getPriority(),
                        c.getEnrolledStudents().stream().map(s -> s.getStudentId()).toList())).toList(),
                data.students().stream().map(s -> java.util.List.of(s.getStudentId(),
                        s.getEnrolledCourses().stream().map(c -> c.getCourseCode()).toList())).toList(),
                Set.copyOf(data.validStudentIds()), Set.copyOf(data.validCourseCodes()),
                java.util.Arrays.asList(data.classroomFile(), data.enrollmentFile(),
                        data.studentListFile(), data.courseListFile()));
    }

    private static java.util.Map<String, Set<String>> memberships(edu.ieu.se302.examscheduler.model.Exam exam) {
        var result = new java.util.HashMap<String, Set<String>>();
        for (var assignment : exam.getAssignments()) {
            Set<String> ids = new HashSet<>();
            assignment.getAssignedStudents().forEach(student -> ids.add(student.getStudentId()));
            assertNull(result.put(assignment.getClassroom().getRoomId(), ids));
        }
        return result;
    }
}
