
package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Classroom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ClassroomFileParserTest {

    @TempDir
    Path tempDir;

    private final ClassroomFileParser parser = new ClassroomFileParser();

    @Test
    void shouldParseValidClassroomFile() throws Exception {
        Path file = tempDir.resolve("classrooms.csv");

        Files.writeString(file,
                "ID;Capacity\n" +
                        "A101;40\n" +
                        "B201;60\n");

        List<Classroom> classrooms = parser.parse(file);

        assertEquals(2, classrooms.size());
        assertEquals("A101", classrooms.get(0).getRoomId());
        assertEquals(40, classrooms.get(0).getCapacity());
        assertEquals("B201", classrooms.get(1).getRoomId());
        assertEquals(60, classrooms.get(1).getCapacity());
    }

    @Test
    void shouldRejectDuplicateClassroomIds() throws Exception {
        Path file = tempDir.resolve("duplicates.csv");

        Files.writeString(file,
                "ID;Capacity\n" +
                        "A101;40\n" +
                        "A101;50\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parse(file)
        );

        assertEquals(3, exception.getLineNumber());
        assertEquals("duplicates.csv", exception.getFileName());
    }

    @Test
    void shouldRejectNonPositiveCapacity() throws Exception {
        Path file = tempDir.resolve("capacity.csv");

        Files.writeString(file,
                "ID;Capacity\n" +
                        "A101;0\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parse(file)
        );

        assertEquals(2, exception.getLineNumber());
    }

    @Test
    void shouldRejectInvalidCapacity() throws Exception {
        Path file = tempDir.resolve("invalid.csv");

        Files.writeString(file,
                "ID;Capacity\n" +
                        "A101;abc\n");

        assertThrows(
                FileFormatException.class,
                () -> parser.parse(file)
        );
    }

    @Test
    void shouldRejectEmptyClassroomFile() throws Exception {
        Path file = tempDir.resolve("empty.csv");

        Files.writeString(file, "ID;Capacity\n");

        FileFormatException exception = assertThrows(
                FileFormatException.class,
                () -> parser.parse(file)
        );

        assertEquals(0, exception.getLineNumber());
    }
}
