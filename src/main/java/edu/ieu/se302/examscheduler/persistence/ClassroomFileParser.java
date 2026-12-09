package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Classroom;

import java.nio.file.Path;
import java.util.List;

/**
 * Parses a plain-text classroom definition file into a list of
 * {@link Classroom} objects.
 *
 * <p>Supported line formats: {@code ID;Capacity} or {@code ID:Capacity}.
 * Lines that do not conform to either format cause a
 * {@link FileFormatException} to be thrown.</p>
 *
 * <p>Design Document: Sections 5.3, 6, 10 — Persistence Layer<br>
 * Owner: Fatih</p>
 */
public class ClassroomFileParser {

    /**
     * Parses the classroom file at the given path.
     *
     * <p>Accepts delimiter {@code ;} or {@code :} between room ID and
     * capacity.</p>
     *
     * @param filePath path to the classroom definition file
     * @return list of parsed classrooms
     * @throws FileFormatException if any line cannot be parsed
     */
    public List<Classroom> parse(Path filePath) throws FileFormatException {
        throw new UnsupportedOperationException("TODO");
    }
}
