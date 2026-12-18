
package edu.ieu.se302.examscheduler.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReferenceListParserTest {

    @TempDir
    Path tempDir;

    private final ReferenceListParser parser = new ReferenceListParser();

    @Test
    void parseIdsShouldReadIdentifiersAndSkipHeader() throws Exception {
        Path file = tempDir.resolve("courses.csv");
        Files.writeString(file,
                "CourseCode;Priority\n" +
                        "CS101;2\n" +
                        "CS102;1\n");

        Set<String> result = parser.parseIds(file);

        assertEquals(Set.of("CS101", "CS102"), result);
    }

    @Test
    void parseIdsShouldRejectInvalidPriority() throws Exception {
        Path file = tempDir.resolve("courses.csv");
        Files.writeString(file,
                "CourseCode;Priority\n" +
                        "CS101;abc\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parseIds(file)
        );

        assertEquals(2, exception.getLineNumber());
    }

    @Test
    void parseIdsShouldRejectEmptyIdentifier() throws Exception {
        Path file = tempDir.resolve("courses.csv");
        Files.writeString(file,
                "CourseCode;Priority\n" +
                        ";2\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parseIds(file)
        );

        assertEquals(2, exception.getLineNumber());
    }

    @Test
    void parseIdsShouldRejectFileWithoutRecords() throws Exception {
        Path file = tempDir.resolve("courses.csv");
        Files.writeString(file, "CourseCode;Priority\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parseIds(file)
        );

        assertEquals(0, exception.getLineNumber());
    }

    @Test
    void parsePrioritiesShouldReadPriorities() throws Exception {
        Path file = tempDir.resolve("courses.csv");
        Files.writeString(file,
                "CourseCode;Priority\n" +
                        "CS101;2\n" +
                        "CS102;1\n");

        Map<String, Integer> result = parser.parsePriorities(file);

        assertEquals(2, result.size());
        assertEquals(2, result.get("CS101"));
        assertEquals(1, result.get("CS102"));
    }

    @Test
    void parsePrioritiesShouldReturnEmptyMapWhenPrioritiesAreMissing() throws Exception {
        Path file = tempDir.resolve("courses.csv");
        Files.writeString(file,
                "CourseCode;Priority\n" +
                        "CS101\n");

        Map<String, Integer> result = parser.parsePriorities(file);

        assertTrue(result.isEmpty());
    }
}
