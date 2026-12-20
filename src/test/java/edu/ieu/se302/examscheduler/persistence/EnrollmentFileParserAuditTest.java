package edu.ieu.se302.examscheduler.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for A04 audit findings on {@link EnrollmentFileParser}.
 * Every test must FAIL before the fix and PASS after.
 */
class EnrollmentFileParserAuditTest {

    @TempDir
    Path tempDir;

    private final EnrollmentFileParser parser = new EnrollmentFileParser();

    // -------------------------------------------------------------------------
    // A04-1: unmatched quote — ['01,02] starts the list with a quote but the
    //         first token '01 has no matching closing quote
    // -------------------------------------------------------------------------

    @Test
    void a04_unmatchedOpenQuote_throwsFileFormatException() throws Exception {
        Path file = tempDir.resolve("unmatched.txt");
        Files.writeString(file, "CS101\n['01,02]\n");

        FileFormatException ex = assertThrows(FileFormatException.class,
                () -> parser.parse(file, Set.of(), Set.of()),
                "Unmatched quote must throw FileFormatException, not StringIndexOutOfBoundsException");

        assertEquals("unmatched.txt", ex.getFileName(),
                "Exception must carry the file name");
        assertEquals(2, ex.getLineNumber(),
                "Exception must carry the physical line number of the student list");
    }

    // -------------------------------------------------------------------------
    // A04-2: lone quote character
    // -------------------------------------------------------------------------

    @Test
    void a04_loneQuoteCharacter_throwsFileFormatException() throws Exception {
        Path file = tempDir.resolve("lone-quote.txt");
        Files.writeString(file, "CS101\n[']\n");

        FileFormatException ex = assertThrows(FileFormatException.class,
                () -> parser.parse(file, Set.of(), Set.of()),
                "A lone quote must throw FileFormatException, not StringIndexOutOfBoundsException");

        assertEquals("lone-quote.txt", ex.getFileName());
        assertEquals(2, ex.getLineNumber());
    }

    // -------------------------------------------------------------------------
    // A04-3: extra closing bracket inside the content
    // -------------------------------------------------------------------------

    @Test
    void a04_strayClosingBracket_throwsFileFormatException() throws Exception {
        Path file = tempDir.resolve("stray-bracket.txt");
        // The student list starts with '[' and ends with ']' so the outer check passes,
        // but there is an extra ']' inside the content.
        Files.writeString(file, "CS101\n[S001, S002]extra]\n");

        // "extra]" won't start with '[' but it ends with ']', so the outer check fails.
        // Test that the parser throws, not silently accepts.
        assertThrows(FileFormatException.class,
                () -> parser.parse(file, Set.of(), Set.of()),
                "Stray bracket or extra content after ']' must throw FileFormatException");
    }

    @Test
    void a04_strayBracketInsideList_throwsFileFormatException() throws Exception {
        Path file = tempDir.resolve("bracket-inside.txt");
        // Bracket inside the content after removing outer brackets
        Files.writeString(file, "CS101\n[S001, S00]2]\n");

        assertThrows(FileFormatException.class,
                () -> parser.parse(file, Set.of(), Set.of()),
                "A bracket character inside the student ID list must throw FileFormatException");
    }

    // -------------------------------------------------------------------------
    // A04-4: properly quoted IDs still work (regression guard)
    // -------------------------------------------------------------------------

    @Test
    void a04_properlyQuotedIds_parsedCorrectly() throws Exception {
        Path file = tempDir.resolve("quoted.txt");
        Files.writeString(file, "CS101\n['S001', 'S002']\n");

        var courses = parser.parse(file, Set.of(), Set.of());

        assertEquals(1, courses.size());
        assertEquals(2, courses.get(0).getEnrollmentCount());
    }
}
