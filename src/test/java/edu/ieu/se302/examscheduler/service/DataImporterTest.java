
package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.persistence.ClassroomFileParser;
import edu.ieu.se302.examscheduler.persistence.EnrollmentFileParser;
import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.persistence.ReferenceListParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DataImporterTest {

    @TempDir
    Path tempDir;

    private DataImporter createImporter() {
        return new DataImporter(
                new ClassroomFileParser(),
                new EnrollmentFileParser(),
                new ReferenceListParser()
        );
    }

    @Test
    void shouldImportValidFiles() throws Exception {
        Path classroomFile = tempDir.resolve("classrooms.csv");
        Path enrollmentFile = tempDir.resolve("enrollment.txt");

        Files.writeString(classroomFile,
                "ID;Capacity\nA101;40\n");

        Files.writeString(enrollmentFile,
                "CS101\n[S001, S002]\n");

        ImportRequest request = new ImportRequest(
                classroomFile, enrollmentFile, null, null
        );

        ImportedData result = createImporter().importFiles(request, null);

        assertEquals(1, result.classrooms().size());
        assertEquals(1, result.courses().size());
        assertEquals(2, result.students().size());
        assertEquals(40, result.totalCapacity());
        assertEquals(2, result.totalEnrollments());
    }

    @Test
    void shouldReusePreviousFilePaths() throws Exception {
        Path classroomFile = tempDir.resolve("classrooms.csv");
        Path enrollmentFile = tempDir.resolve("enrollment.txt");

        Files.writeString(classroomFile,
                "ID;Capacity\nA101;40\n");

        Files.writeString(enrollmentFile,
                "CS101\n[S001]\n");

        DataImporter importer = createImporter();

        ImportedData previous = importer.importFiles(
                new ImportRequest(classroomFile, enrollmentFile, null, null),
                null
        );

        ImportedData result = importer.importFiles(
                new ImportRequest(null, null, null, null),
                previous
        );

        assertEquals(1, result.classrooms().size());
        assertEquals(1, result.courses().size());
        assertEquals(1, result.students().size());
    }

    @Test
    void shouldRejectMissingRequiredFiles() {
        DataImporter importer = createImporter();

        ImportRequest request = new ImportRequest(
                null, null, null, null
        );

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> importer.importFiles(request, null)
        );

        assertEquals("<import>", exception.getFileName());
        assertEquals(0, exception.getLineNumber());
    }

    @Test
    void shouldRejectMalformedClassroomFileAndKeepPreviousData() throws Exception {
        DataImporter importer = createImporter();

        Path classroomFile = tempDir.resolve("classrooms.csv");
        Path enrollmentFile = tempDir.resolve("enrollment.txt");

        Files.writeString(classroomFile, "ID;Capacity\nA101;40\n");
        Files.writeString(enrollmentFile, "CS101\n[S001]\n");

        ImportedData previous = importer.importFiles(
                new ImportRequest(classroomFile, enrollmentFile, null, null),
                null
        );

        Path badFile = tempDir.resolve("bad_classrooms.csv");
        Files.writeString(badFile, "ID;Capacity\nA101;NOT_A_NUMBER\n");

        ImportRequest badRequest = new ImportRequest(
                badFile, enrollmentFile, null, null
        );

        FileFormatException thrown = assertThrows(
                FileFormatException.class,
                () -> importer.importFiles(badRequest, previous)
        );

        assertEquals("bad_classrooms.csv", thrown.getFileName());
        assertEquals(2, thrown.getLineNumber());

        // The previously imported data must remain unchanged.
        assertEquals(1, previous.classrooms().size());
        assertEquals("A101", previous.classrooms().get(0).getRoomId());
    }
}
