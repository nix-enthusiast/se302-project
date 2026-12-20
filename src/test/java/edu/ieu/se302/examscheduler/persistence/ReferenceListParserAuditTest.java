package edu.ieu.se302.examscheduler.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for A05 audit findings on {@link ReferenceListParser}.
 */
class ReferenceListParserAuditTest {

    @TempDir
    Path tempDir;

    private final ReferenceListParser parser = new ReferenceListParser();

    // -------------------------------------------------------------------------
    // A05-1: duplicate ID in parseIds — must throw on the second occurrence
    // -------------------------------------------------------------------------

    @Test
    void a05_duplicateIdInParseIds_throwsFileFormatException() throws Exception {
        Path file = tempDir.resolve("dup-ids.txt");
        Files.writeString(file,
                "StudentID\n"
                + "S001\n"
                + "S002\n"
                + "S001\n"); // duplicate on line 4

        FileFormatException ex = assertThrows(FileFormatException.class,
                () -> parser.parseIds(file),
                "Duplicate ID must throw FileFormatException");

        assertEquals("dup-ids.txt", ex.getFileName());
        assertEquals(4, ex.getLineNumber(),
                "Exception must point to the line of the SECOND occurrence");
    }

    // -------------------------------------------------------------------------
    // A05-2: duplicate course code in parsePriorities — must throw
    // -------------------------------------------------------------------------

    @Test
    void a05_duplicateCourseInParsePriorities_throwsFileFormatException() throws Exception {
        Path file = tempDir.resolve("dup-priorities.txt");
        Files.writeString(file,
                "CourseCode;Priority\n"
                + "CS101;1\n"
                + "CS102;2\n"
                + "CS101;3\n"); // duplicate on line 4

        FileFormatException ex = assertThrows(FileFormatException.class,
                () -> parser.parsePriorities(file),
                "Duplicate course code in priority list must throw FileFormatException");

        assertEquals("dup-priorities.txt", ex.getFileName());
        assertEquals(4, ex.getLineNumber(),
                "Exception must point to the line of the SECOND occurrence");
    }

    // -------------------------------------------------------------------------
    // A05-3: unique IDs — no exception (regression guard)
    // -------------------------------------------------------------------------

    @Test
    void a05_uniqueIds_parsedWithoutException() throws Exception {
        Path file = tempDir.resolve("unique.txt");
        Files.writeString(file,
                "StudentID\n"
                + "S001\n"
                + "S002\n"
                + "S003\n");

        var ids = parser.parseIds(file);
        assertEquals(3, ids.size());
    }
}
