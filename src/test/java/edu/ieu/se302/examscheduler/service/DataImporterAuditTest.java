package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.persistence.ClassroomFileParser;
import edu.ieu.se302.examscheduler.persistence.EnrollmentFileParser;
import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.persistence.ReferenceListParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for A10 and A12 audit findings on {@link DataImporter}
 * and {@link ImportedData}.
 */
class DataImporterAuditTest {

    @TempDir
    Path tempDir;

    private DataImporter importer() {
        return new DataImporter(
                new ClassroomFileParser(),
                new EnrollmentFileParser(),
                new ReferenceListParser());
    }

    // -------------------------------------------------------------------------
    // A10: enrollment file with zero courses (empty or comments only)
    // -------------------------------------------------------------------------

    @Test
    void a10_emptyEnrollmentFile_throwsFileFormatException() throws Exception {
        Path classroomFile = tempDir.resolve("classrooms.txt");
        Path enrollmentFile = tempDir.resolve("empty.txt");
        Files.writeString(classroomFile, "ID;Capacity\nR1;40\n");
        Files.writeString(enrollmentFile, ""); // completely empty

        FileFormatException ex = assertThrows(FileFormatException.class,
                () -> importer().importFiles(
                        new ImportRequest(classroomFile, enrollmentFile, null, null), null),
                "Empty enrollment file must throw FileFormatException");

        assertEquals("empty.txt", ex.getFileName(),
                "Exception must carry the enrollment file name");
    }

    @Test
    void a10_enrollmentFileWithCommentsOnly_throwsFileFormatException() throws Exception {
        Path classroomFile = tempDir.resolve("classrooms.txt");
        Path enrollmentFile = tempDir.resolve("comments-only.txt");
        Files.writeString(classroomFile, "ID;Capacity\nR1;40\n");
        Files.writeString(enrollmentFile, "# just a comment\n// another comment\n");

        FileFormatException ex = assertThrows(FileFormatException.class,
                () -> importer().importFiles(
                        new ImportRequest(classroomFile, enrollmentFile, null, null), null),
                "Comments-only enrollment file must throw FileFormatException");

        assertEquals("comments-only.txt", ex.getFileName());
    }

    @Test
    void a10_validEnrollmentFile_doesNotThrow() throws Exception {
        Path classroomFile = tempDir.resolve("classrooms.txt");
        Path enrollmentFile = tempDir.resolve("valid.txt");
        Files.writeString(classroomFile, "ID;Capacity\nR1;40\n");
        Files.writeString(enrollmentFile, "CS101\n[S001]\n");

        ImportedData data = importer().importFiles(
                new ImportRequest(classroomFile, enrollmentFile, null, null), null);

        assertEquals(1, data.courses().size());
    }

    // -------------------------------------------------------------------------
    // A12: totalCapacity() uses long — no int overflow for large capacities
    // -------------------------------------------------------------------------

    @Test
    void a12_totalCapacityUsesLong_noOverflow() {
        // Two classrooms with capacity Integer.MAX_VALUE each would overflow int
        Classroom huge1 = new Classroom("H1", Integer.MAX_VALUE);
        Classroom huge2 = new Classroom("H2", 1);
        ImportedData data = new ImportedData(
                java.util.List.of(huge1, huge2),
                java.util.List.of(),
                java.util.List.of(),
                java.util.Set.of(), java.util.Set.of(),
                null, null, null, null);

        long cap = data.totalCapacity();
        // int overflow would give a negative number; long must be correct
        assertEquals((long) Integer.MAX_VALUE + 1, cap,
                "totalCapacity() must use long arithmetic to avoid int overflow");
        assertTrue(cap > 0, "totalCapacity() must be positive even for very large capacities");
    }

    @Test
    void a12_normalCapacities_returnCorrectSum() {
        Classroom r1 = new Classroom("R1", 40);
        Classroom r2 = new Classroom("R2", 60);
        ImportedData data = new ImportedData(
                java.util.List.of(r1, r2),
                java.util.List.of(),
                java.util.List.of(),
                java.util.Set.of(), java.util.Set.of(),
                null, null, null, null);

        assertEquals(100L, data.totalCapacity());
    }
}
