
package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Course;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EnrollmentFileParserTest {

    @TempDir
    Path tempDir;

    private final EnrollmentFileParser parser = new EnrollmentFileParser();

    @Test
    void shouldParseValidEnrollmentFile() throws Exception {
        Path file = tempDir.resolve("enrollment.txt");

        Files.writeString(file,
                "CS101\n[S001, S002]\nCS102\n[S003]\n");

        List<Course> courses = parser.parse(file, Set.of(), Set.of());

        assertEquals(2, courses.size());
        assertEquals("CS101", courses.get(0).getCourseCode());
        assertEquals(2, courses.get(0).getEnrollmentCount());
        assertEquals("CS102", courses.get(1).getCourseCode());
        assertEquals(1, courses.get(1).getEnrollmentCount());
    }

    @Test
    void shouldRejectDuplicateCourseEntries() throws Exception {
        Path file = tempDir.resolve("duplicates.txt");

        Files.writeString(file,
                "CS101\n[S001]\nCS101\n[S002]\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parse(file, Set.of(), Set.of())
        );

        assertEquals(3, exception.getLineNumber());
    }

    @Test
    void shouldRejectUnknownCourseCode() throws Exception {
        Path file = tempDir.resolve("unknown-course.txt");

        Files.writeString(file, "CS999\n[S001]\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parse(file, Set.of(), Set.of("CS101"))
        );

        assertEquals(1, exception.getLineNumber());
    }

    @Test
    void shouldRejectUnknownStudentId() throws Exception {
        Path file = tempDir.resolve("unknown-student.txt");

        Files.writeString(file, "CS101\n[S999]\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parse(file, Set.of("S001"), Set.of())
        );

        assertEquals(2, exception.getLineNumber());
    }

    @Test
    void shouldRejectEmptyStudentList() throws Exception {
        Path file = tempDir.resolve("empty-students.txt");

        Files.writeString(file, "CS101\n[]\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parse(file, Set.of(), Set.of())
        );

        assertEquals(2, exception.getLineNumber());
    }
}
