package edu.ieu.se302.examscheduler.persistence;

import edu.ieu.se302.examscheduler.model.Course;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Parses an enrolment file that maps courses to the students sitting them.
 *
 * <p>Only course codes present in {@code validCourses} and student IDs
 * present in {@code validStudents} are accepted; unknown identifiers cause
 * a {@link FileFormatException}.</p>
 *
 * <p>Design Document: Sections 5.3, 6, 10 — Persistence Layer<br>
 * Owner: Fatih</p>
 */
public class EnrollmentFileParser {

    /**
     * Parses the enrolment file and returns the populated course list.
     *
     * @param filePath      path to the enrolment file
     * @param validStudents set of recognised student IDs (from the student
     *                      reference list)
     * @param validCourses  set of recognised course codes (from the course
     *                      reference list)
     * @return list of courses with their student lists populated
     * @throws FileFormatException if any line cannot be parsed or references
     *                             an unknown identifier
     */
    public List<Course> parse(Path filePath,
                               Set<String> validStudents,
                               Set<String> validCourses) throws FileFormatException {
        throw new UnsupportedOperationException("TODO");
    }
}
